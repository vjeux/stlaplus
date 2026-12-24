(*  Title:      program.ML

All programs of the dumps, lifted, and what can be reached from them.
*)

structure Program =
struct

open Core;

datatype item =
  Fun of code * code list                              (*with the functions inside of it*)
| Eval of cx * code list * int
| Skip of cx                                           (*values that are not computed*)
| Inst of marker * inst option * Dump.loc
| Note of Dump.loc
| Data of Dump.loc * con list
| Functor of fctor * item list * Dump.loc;

type program = {file: string, loc: Dump.loc, items: item list, text: string Unsynchronized.ref, number: int};

fun file_name f =
  let
    (*locations of commands have properties in a markup*)
    fun field name s =
      (case first_field ("\^F" ^ name ^ "=") s of
        NONE => NONE
      | SOME (_, rest) => SOME (hd (String.fields (fn c => c = #"\^E" orelse c = #"\^F") rest)));
  in (case the_default f (field "file" f) of ":" => "" | "\^E\^F:\^F" => "" | s => if String.isPrefix "\^E" s then "" else s) end;

fun base_name f = List.last (String.fields (fn c => c = #"/") f);

fun lift_item owner prefix it =
  (case it of
    Elab.IFun t => Fun (Lift.lift_top t)
  | Elab.IEval (e, line) => let val (e', cs) = Lift.lift_eval owner prefix e in Eval (e', cs, line) end
  | Elab.IInst (m, i, l) => Inst (m, i, l)
  | Elab.INote l => Note l
  | Elab.IData (l, cs) => Data (l, cs)
  | Elab.IFctor (f, its, l) => Functor (f, map (lift_item (SOME f) (fctor_name f ^ ".init")) its, l));


(* reading *)

val programs = Unsynchronized.ref ([]: program list);  (*the last one first*)
val state = Unsynchronized.ref ({env = empty_env, fctors = Symtab.empty}: Elab.state);
val errors = Unsynchronized.ref ([]: string list);
val catch_all = Unsynchronized.ref (Inttab.empty: Inttab.set);    (*programs with handlers for every exception*)

fun error_at (l: Dump.loc) msg = errors := (file_name (#file l) ^ ":" ^ string_of_int (#l1 l) ^ ": " ^ msg) :: ! errors;

(*Elaborates everything first, since a program can only be lifted when its functions are complete.*)
fun read tables name =
  Dump.read_file tables name
    (fn Dump.Program (l, ds) =>
          let
            val items = Unsynchronized.ref ([]: Elab.item list);
            val _ = List.app Ledger.topdec ds;
            val _ = Elab.local_cons := [];
            val _ = Elab.catches_all := false;
            val place = {fctor = NONE, prefix = "", items = items};
            val _ = List.app (fn d => state := Elab.top_program place d (! state)
              handle Error (msg, l') => error_at (if #l1 l' = 0 then l else l') msg
                | No_Param s => error_at l ("no parameter " ^ s)
                | exn => (TextIO.print ("FAILED in the program at " ^ file_name (#file l) ^ ":" ^ string_of_int (#l1 l) ^ "\n"); Exn.reraise exn)) ds;
            val _ = (case ! Elab.local_cons of [] => () | cs => items := ! items @ [Elab.IData (no_loc, rev cs)]);
            val number = length (! programs);
            val _ = if ! Elab.catches_all then catch_all := Inttab.update (number, ()) (! catch_all) else ();
            val file = file_name (#file l);
            val prefix = "Init." ^ String.translate (fn c => if Char.isAlphaNum c then String.str c else "_") (base_name file);
            fun name (Elab.IFun t) = top_name t | name (Elab.IEval (_, l)) = "line " ^ string_of_int l | name _ = "item";
            fun lift it = lift_item NONE prefix it
              handle Error e => raise Error e
                | exn => (TextIO.print ("FAILED at " ^ file_name (#file l) ^ ": " ^ name it ^ "\n"); Exn.reraise exn);
            val items' = map lift (rev (! items))
              handle Error (msg, l') => (error_at (if #l1 l' = 0 then l else l') msg; []);
          in programs := {file = file, loc = l, items = items', text = Unsynchronized.ref "", number = number} :: ! programs end
      | Dump.Text s => (case ! programs of {text, ...} :: _ => if ! text = "" then text := s else () | [] => ()));


(* instances *)

fun inst_key NONE = ""
  | inst_key (SOME IK) = "K"
  | inst_key (SOME (IM (m, i))) = string_of_int (marker_id m) ^ (case i of NONE => "" | _ => "." ^ inst_key i);

fun resolve NONE i = i
  | resolve (SOME cur) i = Option.map (view_inst (SOME cur)) i;


(* reachability *)

(*The functions that stand for the arguments of functors, with those inside of them.*)
val impl_codes = Unsynchronized.ref (Symtab.empty: (code * code list) Symtab.table);  (*marker, path*)
fun impl_key m (Param {path, ...}) = string_of_int (marker_id m) ^ " " ^ path;

type use = {code: code, inst: inst option, given: int};

val reached = Unsynchronized.ref (Symtab.empty: (code * inst option) Symtab.table);
val closures = Unsynchronized.ref (Symtab.empty: use Symtab.table);
val prims = Unsynchronized.ref (Symtab.empty: (string * Dump.ty * int) Symtab.table);
val params = Unsynchronized.ref (Symtab.empty: (param * inst) Symtab.table);

fun code_key c i = string_of_int (code_id c) ^ ":" ^ inst_key i;

fun prim_key n ty = n ^ " " ^ Elab.prim_desc n ty;

fun reach work =
  (case work of
    [] => ()
  | (e, cur) :: rest =>
      let
        val more = Unsynchronized.ref rest;
        fun code c i =
          let val key = code_key c i in
            if Symtab.defined (! reached) key then ()
            else (Unsynchronized.change reached (Symtab.update (key, (c, i))); more := (code_body c, i) :: ! more)
          end;
        fun param_at cur p =
          (case cur of
            SOME (inst as IM _) =>
              let
                val Param {path, ...} = p;
                val key = inst_key cur ^ " " ^ path;
                val _ = (case outer_param inst p of SOME (owner, q) => param_at (SOME owner) q | NONE => ());
              in
                if Symtab.defined (! params) key then ()
                else
                  (Unsynchronized.change params (Symtab.update (key, (p, inst)));
                    (case inst of
                      IM (m, owner) =>
                        (case Symtab.lookup (! impl_codes) (impl_key m p) of
                          SOME (c, _) => more := (code_body c, owner) :: ! more
                        | NONE => ())
                    | IK => ());
                    case ent_cx (param_ent inst p) of
                      XTop (t, i) =>
                        (case top_def t of
                          Function _ =>
                            let val c = Lift.code_of_top t in
                              Unsynchronized.change closures (Symtab.update (code_key c i ^ "/0", {code = c, inst = i, given = 0}));
                              code c i
                            end
                        | _ => ())
                    | _ => ())
              end
          | _ => ());
        fun param p = param_at cur p;
        fun go e () =
          (case e of
            XCall (c, i, es) => (code c (resolve cur i); fold go es ())
          | XFun (c, i, k, es) =>
              let
                val i' = resolve cur i;
                val key = code_key c i' ^ "/" ^ string_of_int k;
              in
                Unsynchronized.change closures (Symtab.update (key, {code = c, inst = i', given = k}));
                code c i';
                fold go es ()
              end
          | XPrim (n, ty, es) =>
              (Unsynchronized.change prims (Symtab.map_default (prim_key n ty, (n, ty, 0)) (fn (n, ty, k) => (n, ty, k + 1)));
                fold go es ())
          | XPrimRef (n, ty) =>
              Unsynchronized.change prims (Symtab.map_default (prim_key n ty, (n, ty, 0)) (fn (n, ty, k) => (n, ty, k + 1)))
          | XParam p => param p
          | XArg (p, es) => (param p; fold go es ())
          | _ => fold_cx go e ());
        val _ = go e ();
      in reach (! more) end);

val fctor_items = Unsynchronized.ref (Inttab.empty: item list Inttab.table);

fun eval_items cur items =
  items |> maps (fn it =>
    (case it of
      Eval (e, _, _) => [(e, cur)]
    | Inst (m, i, _) =>
        (*the body of the functor is evaluated for each instance*)
        let
          val inst = SOME (IM (m, resolve cur i));
          val Fctor {id, ...} = marker_fctor m;
        in (case Inttab.lookup (! fctor_items) id of SOME its => eval_items inst its | NONE => []) end
    | _ => []));

fun note_fctors ps =
  let
    fun item it =
      (case it of
        Functor (f, its, _) => (Unsynchronized.change fctor_items (Inttab.update (fctor_id f, its)); List.app item its)
      | _ => ());
  in List.app (fn p: program => List.app item (#items p)) ps end;

end;
