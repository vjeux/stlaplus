(*  Title:      gen.ML

Functions of the core language become functions of Blood. Values that are still needed after a call that may collect
garbage are saved in a frame of the second stack, which is opened as late as possible.
*)

structure Gen =
struct

open Core Blood;

val vm = T "vm";
val mvm = T "mut vm";
(*The memory, which a function looks up once.*)
val memory = T "mem";


(* names *)

val namespace = "isabelle";

(*Names are looked up from the inside of the function's own name to the outside. One that would find something else on
  its way gets the name of the package.*)
val scopes = Unsynchronized.ref ([]: string list);

fun enter_scope name =
  let
    val parts = String.fields (fn c => c = #".") name;
    val outer = take (length parts - 1) parts;
  in scopes := map (fn n => space_implode "." (take n outer) ^ ".") (1 upto length outer) end;

fun q name =
  if exists (fn p => Symtab.defined (! Elab.used_names) (p ^ name)) (! scopes) then namespace ^ "." ^ name else name;


(* codes and instances *)

fun type_text IK = "K"
  | type_text (IM (m, NONE)) = q (marker_name m)
  | type_text (IM (m, SOME i)) = q (marker_name m) ^ "<" ^ type_text i ^ ">";

fun code_text c i =
  (case (code_owner c, i) of
    (NONE, _) => q (code_name c)
  | (SOME _, SOME i) => q (code_name c) ^ "<" ^ type_text i ^ ">"
  | (SOME _, NONE) => raise Error ("instance of " ^ code_name c, code_loc c));

(*Closures: which functions become values, with how many of their arguments.*)
val closure_uses = Unsynchronized.ref (Inttab.empty: int list Inttab.table);       (*code: numbers of given arguments*)
val fctor_closures = Unsynchronized.ref (Inttab.empty: (int * int) list Inttab.table);     (*functor: (code, given) in order*)

fun given_suffix k = if k = 0 then "" else string_of_int k;

fun closure_index f c k =
  find_index (fn (a, b) => a = code_id c andalso b = k) (Inttab.lookup_list (! fctor_closures) (fctor_id f));

(*The names of its code word and of its value. A function inside of this one can have the same name: then it is another one.*)
fun closure_name what c k =
  let fun free n = if Symtab.defined (! Elab.used_names) n then free (n ^ "_") else n
  in free (code_name c ^ "_" ^ what ^ given_suffix k) end;

(*The code word of a closure.*)
fun code_word c i k =
  (case (code_owner c, i) of
    (NONE, _) => q (closure_name "c" c k)
  | (SOME f, SOME i) => q (fctor_name f) ^ ".code<" ^ type_text i ^ ">(" ^ string_of_int (closure_index f c k) ^ ")"
  | _ => raise Error ("instance of " ^ code_name c, code_loc c));
(*A closure without values: there are no free variables, and the arguments that it got are all ().*)
fun no_values c k = null (code_env c) andalso forall (fn PN [] => true | _ => false) (take k (code_pars c));
fun code_value c i k =
  (case (code_owner c, i) of
    (NONE, _) => q (closure_name "f" c k)
  | (SOME f, SOME i) => q (fctor_name f) ^ ".fun_<" ^ type_text i ^ ">(" ^ string_of_int (closure_index f c k) ^ ")"
  | _ => raise Error ("instance of " ^ code_name c, code_loc c));

fun slot_text t i =
  (case (top_owner t, i) of
    (NONE, _) => q (top_name t)
  | (SOME f, SOME i) => q (fctor_name f) ^ ".at<" ^ type_text i ^ ">(" ^ q (top_name t) ^ ")"
  | _ => raise Error ("instance of " ^ top_name t, top_loc t));

(*Shapes of unknown calls and functions of the runtime that depend on a number.*)
val apply_shapes = Unsynchronized.ref (Inttab.empty: int list Inttab.table);
val arities = Unsynchronized.ref (Symtab.empty: Inttab.set Symtab.table);
fun arity name n = (Unsynchronized.change arities (Symtab.map_default (name, Inttab.empty) (Inttab.update (n, ()))); name ^ string_of_int n);

fun shape_text ns = space_implode "_" (map string_of_int ns);
val shapes = Unsynchronized.ref (Symtab.empty: int list Symtab.table);
fun note_shape ns = (Unsynchronized.change shapes (Symtab.update (shape_text ns, ns)); shape_text ns);
val ap_shapes = Unsynchronized.ref (Symtab.empty: int list Symtab.table);
fun note_ap ns = (Unsynchronized.change ap_shapes (Symtab.update (shape_text ns, ns)); ignore (note_shape ns));
(*A function that has opened a frame has looked at the limit.*)
fun ap_text looked ns = (note_ap ns; (if looked then "ap_" else "look_ap_") ^ shape_text ns);


fun call_shape es = map (fn XTuple es => length es | XUnit => 0 | _ => 1) es;


(* variables *)

type vset = var Inttab.table;

fun is_root (v: var) = #rep v = RV andalso not (#imm v);
fun is_empty (s: vset) = Inttab.is_empty s;
fun mem (v: var) (s: vset) = Inttab.defined s (#id v);
fun add (v: var) (s: vset) = if is_root v then Inttab.update (#id v, v) s else s;
fun union (a: vset) (b: vset) : vset = if Inttab.size a < Inttab.size b then Inttab.fold Inttab.update a b else Inttab.fold Inttab.update b a;
val union_all = fn sets => fold union sets Inttab.empty;
fun remove (v: var) (s: vset) : vset = if Inttab.defined s (#id v) then Inttab.delete (#id v) s else s;

(*Variables of an expression that hold references, without those that are bound in it.*)
fun fv e : vset =
  let
    fun bind (v: var) (occ, bnd) = (occ, Inttab.update (#id v, ()) bnd);
    fun go e (acc as (occ, bnd)) =
      (case e of
        XVar v => (add v occ, bnd)
      | XLet (v, a, b, _) => bind v acc |> go a |> go b
      | XMatch (es, cs, _, _) =>
          acc |> fold go es |> fold (fn {pats, body, ...} => fold (fold bind o pat_vars) pats #> fold (fold_pat_cx go) pats #> go body) cs
      | XHandle (a, v, b) => bind v acc |> go a |> go b
      | _ => fold_cx go e acc);
    val (occ, bnd) = go e (Inttab.empty, Inttab.empty);
  in Inttab.fold (fn (i, _) => if Inttab.defined occ i then Inttab.delete i else I) bnd occ end;

val gcs = Analysis.can_gc;

(*Whether v is needed after some point in e where garbage may be collected; after: whether it is needed after e.*)
fun crosses (v: var) =
  let
    fun has e = mem v (fv e);
    fun args es after =
      let
        fun go [] _ = false
          | go (e :: rest) prior =
              let
                val self = (case e of XVar w => eq_var (v, w) | _ => false);
                val later = exists has rest;
              in go1 e (after orelse later orelse prior) orelse go rest (prior orelse self) end;
      in go es false end
    and go1 e after =
      if not (gcs e) then false
      else if not after andalso not (has e) then false
      else
        (case e of
          XCall (c, i, es) => args es after orelse after andalso Analysis.call_gc c i
        | XArg (p, es) => args es after orelse after andalso Analysis.arg_gc p
        | XApp (f, es) => args (f :: es) after orelse after
        | XLet (_, a, b, _) => go1 a (after orelse has b) orelse go1 b after
        | XSeq (a, b, _) => go1 a (after orelse has b) orelse go1 b after
        | XIf (a, b, c, _) => go1 a (after orelse has b orelse has c) orelse go1 b after orelse go1 c after
        | XMatch (es, cs, _, _) =>
            args es (after orelse exists (has o #body) cs) orelse exists (fn {body, ...} => go1 body after) cs
        | XHandle (a, _, b) => go1 a (after orelse has b) orelse go1 b after
        | XWhile (a, b) => after orelse has a orelse has b
        | XPrim (n, _, es) => args es after orelse after andalso Prim.may_collect n
        | XCon (_, es) => args es after
        | XTuple es => args es after
        | XList es => args es after
        | XFun (_, _, _, es) => args es after
        | XSel (_, e) => go1 e after
        | XRaise (e, _) => go1 e after
        | XExn (i, _, e) => args [i, e] after
        | XSet (_, _, e) => go1 e after
        | _ => after);
  in fn e => go1 e false end;

(*Whether arguments of a call need room in a frame while later ones are evaluated.*)
fun args_cross es (live: vset) =
  let
    fun is_value e = (case e of XVar _ => false | _ => not (Simp.atom e));
    fun go [] _ = false
      | go (e :: rest) prior =
          gcs e andalso (prior orelse not (is_empty live) orelse exists (not o is_empty o fv) rest) orelse
          go rest (prior orelse is_value e orelse not (is_empty (fv e)));
  in go es false end;


(* the state of one function *)

type st =
 {code: code,
  names: string Inttab.table Unsynchronized.ref,
  used: Symtab.set Unsynchronized.ref,
  frame: bool Unsynchronized.ref,
  depth: int Unsynchronized.ref,
  polls: bool Unsynchronized.ref,         (*needs a look at the collector at the start*)
  looping: bool,                          (*calls itself in the end*)
  group: int,
  handlers: int Unsynchronized.ref,
  code_words: (var * string) option Unsynchronized.ref};      (*a function whose code word has a name*)

val reserved = Symtab.make_set ["h", "v", "vm", "sf", "mem"];

fun fresh_name ({used, ...}: st) base =
  let
    val base = if base = "_" orelse base = "" then "x" else base;
    fun taken n = Symtab.defined (! used) n orelse Symtab.defined reserved n orelse Symtab.defined (! Elab.used_names) n;
    fun try_name i =
      let val n = base ^ (if Char.isDigit (String.sub (base, size base - 1)) then "_" else "") ^ string_of_int i
      in if taken n then try_name (i + 1) else n end;
    val n = if taken base then try_name 2 else base;
    val _ = Unsynchronized.change used (Symtab.update (n, ()));
  in n end;

fun name_var (st: st) (v: var) =
  (case Inttab.lookup (! (#names st)) (#id v) of
    SOME n => n
  | NONE =>
      let
        val n = fresh_name st (#name v);
        val _ = Unsynchronized.change (#names st) (Inttab.update (#id v, n));
      in n end);

fun is_text (T _) = true | is_text _ = false;

(*Exceptions that are declared at the top level: their identity is a constant.*)
val fixed_exns = Unsynchronized.ref (Inttab.empty: Inttab.set);
fun is_fixed t = Inttab.defined (! fixed_exns) (top_id t);
(*Packets for those without a value: slot, name, place.*)
val packets = Unsynchronized.ref (Symtab.empty: (top * string * Dump.loc) Symtab.table);

fun conv x from to =
  if from = to then x
  else
    (case (from, to) of
      (RB, RV) => (case x of T "true" => T "vtrue" | T "false" => T "vfalse" | _ => Call ("vbool", [x], false))
    | (RV, RB) => (case x of T "vtrue" => T "true" | T "vfalse" => T "false" | _ => Meth (x, "b", []))
    | (RU, RV) => T "unit"
    | (RU, RB) => T "false"
    | (_, RU) => T "()"
    | _ => x);

fun is_block e = (case e of If _ => true | Try _ => true | Raise _ => true | _ => false);

(*Frames of a function that only needs them if the functions given to its functor collect garbage.*)
val conditional = Unsynchronized.ref false;
val opened = Unsynchronized.ref false;

fun keep (st: st) x =
  let val d = ! (#depth st) in
    #depth st := d + 1;
    if ! conditional then Call ("keep_if", [T "K.collects()", x, T "sf", T (string_of_int d), memory, mvm], false)
    else Call ("keep", [x, T "sf", T (string_of_int d), memory, mvm], false)
  end;

(*The end of a frame, for a value that is computed before or for a call that comes next.*)
fun leave x =
  if ! conditional then Call ("leave_if", [T "K.collects()", x, T "sf", mvm], false) else Call ("leave", [x, T "sf", mvm], false);
fun back () = if ! conditional then Do (Call ("back_if", [T "K.collects()", T "sf", mvm], false), 0) else Set ("vm.sp", T "sf");

(*A frame for k values, and m more for a look at the limit.*)
fun frame_text k m = string_of_int k ^ (if m = 0 then "" else "_" ^ string_of_int m);
fun frame name k m =
  (Unsynchronized.change arities (Symtab.map_default (name, Inttab.empty) (Inttab.update (1000 * k + m, ()))); name ^ frame_text k m);

(*Opens a frame with everything that is needed from here on. What is only passed to the call that comes next is not in it: the
  function that is called saves its arguments itself. But the look at the limit comes before that.*)
fun open_frame (st: st) (live: vset) (passing: vset) =
  if ! (#frame st) then []
  else
    let
      fun names_of vs = sort_strings (map (name_var st o #2) (Inttab.dest vs));
      (*at least one word, so that deep recursion is noticed*)
      val (kept, passed) =
        (case (names_of live, names_of (Inttab.fold (fn (i, _) => fn s => if Inttab.defined s i then Inttab.delete i s else s) live passing)) of
          ([], []) => (["unit"], [])
        | ([], x :: xs) => ([x], xs)
        | r => r);
      val (k, m) = (length kept, length passed);
    in
      #frame st := true;
      #depth st := k;
      opened := true;
      let
        val (kind, fails) = if #fails (Analysis.code_props (#code st)) then ("", true) else ("_quiet", false);
        val xs = map T (kept @ passed) @ [memory, mvm];
      in
        [Let ("sf",
          if ! conditional then Call (frame ("enter_if" ^ kind) k m, T "K.collects()" :: xs, fails)
          else Call (frame ("enter" ^ kind) k m, xs, fails), 0)]
      end
    end;

(*The same for a call. If other calls come first, for its arguments, all of them are needed longer.*)
fun open_for (st: st) (live: vset) e es = if exists gcs es then open_frame st (union live (fv e)) Inttab.empty else open_frame st live (fv e);

(*A call whose arguments need no other calls.*)
fun is_simple_call e =
  (case e of
    XCall (_, _, es) => not (exists gcs es)
  | XArg (_, es) => not (exists gcs es)
  | XApp (f, es) => not (exists gcs (f :: es))
  | XPrim (_, _, es) => not (exists gcs es)
  | XIf (XIs _, a, b, _) => is_simple_call a andalso is_simple_call b
  | _ => false);

(*The same for a list of arguments. If there is only one call among them, what it gets is not needed after it.*)
fun open_for_args (st: st) (live: vset) es =
  (case List.partition gcs es of
    ([e], others) =>
      if is_simple_call e then open_frame st (union live (union_all (map fv others))) (fv e)
      else open_frame st (union live (union_all (map fv es))) Inttab.empty
  | _ => open_frame st (union live (union_all (map fv es))) Inttab.empty);

fun scoped (st: st) f =
  let
    val frame = ! (#frame st);
    val depth = ! (#depth st);
    val r = f ();
  in #frame st := frame; #depth st := depth; r end;

fun con_tag (c: con) = #name c;

(*The value x after the statements s. Nothing is lost when only its effect is wanted.*)
fun result s x from want =
  if from = want then (s, x)
  else if want = RU then (if is_text x then (s, T "()") else (s @ [Let ("_", x, 0)], T "()"))
  else if from = RU then ((if is_text x then s else s @ [Do (x, 0)]), T (if want = RB then "false" else "unit"))
  else (s, conv x from want);

fun conjunction ts = (case ts of [] => T "true" | t :: ts => fold (fn d => fn c => Op ("&&", c, d)) ts t);

(*How often the tests of a pattern look at the value.*)
fun looks p =
  let fun fields ps = length (filter (fn p => looks p > 0) ps) in
    (case p of
      PWild => 0
    | PVar _ => 0
    | PAs (_, p) => looks p
    | PCon ({nullaries, blocks, ...}, ps, _) => (if nullaries + blocks = 1 then 0 else 1) + fields ps
    | PTuple ps => fields ps
    | PExn (_, _, p) => 1 + (case p of SOME p => fields [p] | NONE => 0)
    | PRef p => fields [p]
    | _ => 1)
  end;

(*Tests and variables of a pattern for a value: x for the tests, y for the variables.*)
fun pattern (st: st) used gen_id p (x, y) =
  let
    (*a field that several tests look at is read once for them*)
    fun part f p =
      if looks p < 2 then pattern st used gen_id p (f x, f y)
      else
        let val n = fresh_name st "t"; val (ts, bs) = pattern st used gen_id p (T n, f y)
        in ([With (n, f x, conjunction ts)], bs) end;
    fun field i x = Meth (x, "a", [T (string_of_int i), memory]);
    fun fields ps = let val rs = map_index (fn (i, p) => part (field i) p) ps in (maps #1 rs, maps #2 rs) end;
  in
    (case p of
      PWild => ([], [])
    | PVar v => ([], if used v then [(v, y)] else [])
    | PAs (v, p) =>
        let val (ts, bs) = pattern st used gen_id p (x, y)
        in (ts, if used v then (v, y) :: bs else bs) end
    | PCon ({name = name0, nullary, nullaries, blocks, ...}, ps, whole) =>
        let val name = q name0 in
        if nullary then
          ((if nullaries + blocks = 1 then []
            else if nullaries = 1 then [Not (Meth (x, "ptr", []))]
            else [Op ("==", x, T name)]), [])
        else
          let
            val test =
              if nullaries = 0 andalso blocks = 1 then []
              else if blocks = 1 then [Meth (x, "ptr", [])]
              else if nullaries = 0 then [Op ("==", Meth (x, "tag", [memory]), T name)]
              else [Meth (x, "is", [T name, memory])];
            val (ts, bs) = fields ps;
            val _ = if is_some whole andalso used (the whole) then raise Error ("layered pattern", no_loc) else ();
          in (test @ ts, bs) end
        end
    | PTuple ps => fields ps
    | PInt n => if Static.small n then ([Op ("==", x, T (Static.int n))], []) else ([Call ("Int.eq", [x, T (Static.int n), vm], false)], [])
    | PChr n => ([Op ("==", x, T (char_text n))], [])
    | PWord n => ([Op ("==", x, T ("word(" ^ string_of_int n ^ ")"))], [])
    | PLarge n => ([Call ("LargeWord.is", [x, T (string_of_int n), vm], false)], [])
    | PStr s => ([Call ("str_eq", [x, T (Static.string s), vm], false)], [])
    | PBool true => ([Meth (x, "b", [])], [])
    | PBool false => ([Not (Meth (x, "b", []))], [])
    | PExn (id, _, arg) =>
        let
          val test = Op ("==", Meth (x, "a", [T "0", memory]), gen_id id);
          val (ts, bs) = (case arg of SOME p => part (field 2) p | NONE => ([], []));
        in (test :: ts, bs) end
    | PRef p => part (fn x => Call ("get", [x, memory], false)) p)
  end

and char_text n =
  if n >= 32 andalso n < 127 andalso n <> 39 andalso n <> 92 then "chr('" ^ String.str (Char.chr n) ^ "')"
  else "chr(" ^ string_of_int n ^ ")";


(* expressions *)

fun find_clause conds = (case conds of [] => NONE | cs => SOME (conjunction cs));

(*A value: statements that come first, and the expression. live: what is needed later in this function.*)
fun value (st: st) (live: vset) e want : bs list * bx =
  (case e of
    XVar v => ([], if #rep v = RU then conv (T "()") RU want else conv (T (name_var st v)) (#rep v) want)
  | XTop (t, i) => ([], conv (if is_fixed t then Call ("exn_id", [T (slot_text t i)], false) else Call ("global", [T (slot_text t i), memory], false)) RV want)
  | XParam (Param {name, ...}) =>
      (case code_owner (#code st) of
        SOME g => ([], conv (Call (q (fctor_name g) ^ ".val_" ^ name ^ "<K>", [mvm], false)) RV want)
      | NONE => raise Error ("argument of a functor", no_loc))
  | XInt n => ([], conv (T (Static.int n)) RV want)
  | XChr n => ([], conv (T (char_text n)) RV want)
  | XWord n => ([], conv (T ("word(" ^ string_of_int n ^ ")")) RV want)
  | XLarge n => ([], conv (Call ("large", [T (string_of_int n), mvm], false)) RV want)
  | XReal s => ([], conv (Call ("real", [T (real_text s), mvm], false)) RV want)
  | XStr s => ([], conv (T (Static.string s)) RV want)
  | XBool b => ([], conv (T (if b then "true" else "false")) RB want)
  | XUnit => ([], conv (T "()") RU want)
  | XCon0 c => ([], conv (T (q (#name c))) RV want)
  | XPrimRef (n, _) => raise Error ("primitive as a value: " ^ n, no_loc)
  | XExnId _ => ([], conv (Call ("new_exn", [mvm], false)) RV want)
  | XIs (e, c, i, k) =>
      (case (e, ! (#code_words st)) of
        (XVar v, SOME (w, name)) => if eq_var (v, w) then ([], conv (Op ("==", T name, T (code_word c i k))) RB want) else test_code st live e c i k want
      | _ => test_code st live e c i k want)
  | XWaits (e, m) => test_waits st live e m want
  | XSel (i, e) =>
      let val (s, x) = value st live e RV
      in result s (Meth (x, "a", [T (string_of_int i), memory])) RV want end
  | XCon (c, es) =>
      let
        val (s, xs) = args st live (map (rpair RV) es);
        val x =
          (case (#name c, xs) of
            ("cons", [a, b]) => Call ("cons", [a, b, memory, mvm], false)
          | ("SOME", [a]) => Call ("some", [a, memory, mvm], false)
          | ("ref", [a]) => Call ("ref_", [a, memory, mvm], false)
          | (n, _) => Call (arity "con" (length xs), T (q n) :: xs @ [memory, mvm], false));
      in result s x RV want end
  | XTuple es =>
      let val (s, xs) = args st live (map (rpair RV) es)
      in result s (Call (arity "tup" (length xs), xs @ [memory, mvm], false)) RV want end
  | XList es =>
      let
        val (s, xs) = args st live (map (rpair RV) es);
        val n = length xs;
      in
        result s
          (if n = 1 then Call ("cons", [hd xs, T "nil", memory, mvm], false)
           else if n <= 8 then Call (arity "list" n, xs @ [memory, mvm], false)
           else Call ("list", [Arr xs, memory, mvm], false)) RV want
      end
  | XFun (c, i, k, []) => ([], conv (T (code_value c i k)) RV want)
  | XFun (c, i, k, es) =>
      let
        val vars = code_params c;
        val (s, xs) = args st live (map (rpair RV) es);
      in result s (Call (arity "closure" (length xs), T (code_word c i k) :: xs @ [memory, mvm], false)) RV want end
  | XExn (i, n, e) =>
      let val (s, xs) = args st live [(i, RV), (e, RV)]
      in result s (Call ("exn_value", [hd xs, T (Static.string n), List.last xs, mvm], false)) RV want end
  | XCall (c, i, es) =>
      let
        val {fails, ...} = Analysis.code_props c;
        val deeper = Analysis.is_endless c andalso Analysis.is_endless (#code st) andalso
          (case Inttab.lookup (! Analysis.groups) (code_id c) of SOME (g, _) => g = #group st | NONE => false);
        val s0 = if Analysis.call_gc c i andalso (deeper orelse not (is_empty live)) then open_for st live e es else [];
        val _ = note_call st c;
        val reps = map (fn v: var => #rep v) (code_params c);
        val (s, xs) = args st live (es ~~ reps);
      in result (s0 @ s) (Call (code_text c i, xs @ [mvm], fails)) (code_ret c) want end
  | XArg (p as Param {name, ...}, es) =>
      let
        val {fails, ...} = Analysis.param_props p;
        val f =
          (case code_owner (#code st) of
            SOME g => q (fctor_name g) ^ ".arg_" ^ name ^ "<K>"
          | NONE => raise Error ("argument of a functor", no_loc));
        val s0 = if Analysis.arg_gc p andalso not (is_empty live) then open_for st live e es else [];
        val (s, xs) = args st live (map (rpair RV) es);
      in result (s0 @ s) (Call (f, xs @ [mvm], fails)) (param_ret p) want end
  | XApp (f, es) =>
      let
        val sizes = call_shape es;
        val flat = f :: maps (fn XTuple es => es | XUnit => [] | e => [e]) es;
        val s0 = if not (is_empty live) then open_for st live e flat else [];
        val (s, xs) = args st live (map (rpair RV) flat);
      in result (s0 @ s) (Call (ap_text (! (#frame st) andalso not (! conditional)) sizes, xs @ [mvm], true)) RV want end
  | XPrim (n, ty, es) =>
      let
        val {args = reps, ret, gen, ...} = Analysis.prim_info (n, ty);
        val reps = if length reps = length es then reps else raise Error ("primitive " ^ n ^ " with " ^ string_of_int (length es) ^ " arguments", no_loc);
        val s0 = if Prim.may_collect n andalso not (is_empty live) then open_for st live e es else [];
        val (s, xs) = args st live (es ~~ reps);
        val x = gen xs;
        (*one that this program does not have fails without looking at its arguments, which come first*)
        val s1 = (case x of Call ("missing", _, _) => map (fn y => Let ("_", y, 0)) (filter_out is_text xs) | _ => []);
      in result (s0 @ s @ s1) x ret want end
  | XLet (v, a, b, line) =>
      let
        val (s1, x) = value st (union live (remove v (fv b))) a (#rep v);
        val s2 = define st v x b line;
        val (s3, y) = value st live b want;
      in (s1 @ s2 @ s3, y) end
  | XSeq (a, b, line) =>
      let
        val s1 = effect st (union live (fv b)) a line;
        val (s2, y) = value st live b want;
      in (s1 @ s2, y) end
  | XIf (a, b, c, _) =>
      let
        (*one frame for all calls that can come after a test for the usual functions*)
        val s0 = (case a of XIs _ => if is_simple_call e andalso not (is_empty live) then open_frame st live (fv e) else [] | _ => []);
        (*several tests of the same function: its code word is read once*)
        val before = ! (#code_words st);
        val s0 = s0 @
          (case (a, c) of
            (XIs (XVar v, _, _, _), XIf (XIs (XVar w, _, _, _), _, _, _)) =>
              if eq_var (v, w) andalso (case before of SOME (u, _) => not (eq_var (u, v)) | NONE => true) then
                let val name = fresh_name st "c"
                in (#code_words st := SOME (v, name); [Let (name, Call ("code_of", [T (name_var st v), memory], false), 0)]) end
              else []
          | _ => []);
        val (s, x) = value st (union live (union (fv b) (fv c))) a RB;
        val s = s0 @ s;
        fun both b1 c1 = If (x, b1, c1);
        val r =
         (case (b, c) of
          (XBool true, XBool false) => result s x RB want
        | (XBool false, XBool true) => result s (negate x) RB want
        | (_, XBool false) =>
            (case scoped st (fn () => value st live b RB) of
              ([], y) => if is_block y then (s, both (block st live b want) [Val (conv (T "false") RB want)]) else result s (Op ("&&", x, y)) RB want
            | _ => (s, both (block st live b want) [Val (conv (T "false") RB want)]))
        | (XBool true, _) =>
            (case scoped st (fn () => value st live c RB) of
              ([], y) => if is_block y then (s, both [Val (conv (T "true") RB want)] (block st live c want)) else result s (Op ("||", x, y)) RB want
            | _ => (s, both [Val (conv (T "true") RB want)] (block st live c want)))
        | _ => (s, both (block st live b want) (block st live c want)));
        val _ = #code_words st := before;
      in r end
  | XMatch (es, cs, k, l) =>
      let
        val (s, e') = match st live es cs k l (fn b => block st live b want);
      in (s, e') end
  | XRaise (e, l) =>
      (case e of
        XExn (i, n, a) =>
          (case (i, a, case i of XTop (t, _) => is_fixed t | _ => false) of
            (XTop (t, inst), XUnit, true) =>
             (Unsynchronized.change packets (Symtab.update (Static.location l, (t, n, l)));
              ([], Raise (Call ("exn0", [T (slot_text t inst), T (Static.string n), T (Static.location l)], false))))
          | _ =>
              let val (s, xs) = args st live [(i, RV), (a, RV)]
              in (s, Raise (Call ("exn", [hd xs, T (Static.string n), List.last xs, T (Static.location l), mvm], false))) end)
      | _ =>
          let val (s, x) = value st live e RV
          in (s, Raise (Call ("raise_", [x, T (Static.location l), mvm], false))) end)
  | XHandle (a, v, b) =>
      if not (Analysis.can_fail a) then value st live a want
      else
        let
          val live' = union live (remove v (fv b));
          val s0 = if gcs a andalso not (is_empty live') then open_frame st (union live' (fv a)) Inttab.empty else [];
          val h = fresh_name st "h1";
          val body = block st live' a want;
          val handler = scoped st (fn () =>
            let
              val s1 = define st v (Call ("closed", [T "v"], false)) b 0;
            in Set ("vm.sp", T h) :: s1 @ block st live b want end);
        in (s0 @ [Let (h, Call ("vm.top", [], false), 0)], Try (body, handler)) end
  | XWhile (a, b) =>
      let
        val live' = union live (union (fv a) (fv b));
        val s0 = if is_empty live' then [] else open_frame st live' Inttab.empty;
        val body = scoped st (fn () =>
          let
            val (s1, x) = value st live' a RB;
            val s2 = effect st live' b 0;
          in Do (Call ("vm.look", [], false), 0) :: s1 @ [Do (If (negate x, [Break], []), 0)] @ s2 end);
      in (s0 @ [Loop body], conv (T "()") RU want) end
  | XSet (t, i, XExnId _) =>
      let val x = if is_fixed t then Call ("exn_id", [T (slot_text t i)], false) else Call ("new_exn", [mvm], false)
      in ([Do (Call ("set_g", [T (slot_text t i), x, vm], false), 0)], conv (T "()") RU want) end
  | XSet (t, i, e) =>
      let val (s, x) = value st live e RV
      in (s @ [Do (Call ("set_g", [T (slot_text t i), x, vm], false), 0)], conv (T "()") RU want) end
  | XLam _ => raise Error ("function", no_loc)
  | XFix _ => raise Error ("functions", no_loc))

and test_waits st live e m want =
  let val (s, x) = value st live e RV
  in result s (Call ("waits" ^ string_of_int m, [x, vm], false)) RB want end

and test_code st live e c i k want =
  let val (s, x) = value st live e RV
  in result s (Call ("is_code", [x, T (code_word c i k), memory], false)) RB want end

and param_ret (Param {ty, ...}) =
  let val (_, r) = strip_fun ty in rep_of r end

and negate x =
  (case x of
    Not y => y
  | T "true" => T "false"
  | T "false" => T "true"
  | Op ("==", a, b) => Op ("!=", a, b)
  | Op ("!=", a, b) => Op ("==", a, b)
  | _ => Not x)

and real_text s =
  let
    val s' = String.translate (fn #"~" => "-" | #"E" => "e" | c => String.str c) s;
  in if exists_string (fn c => c = "." orelse c = "e") s' then s' else s' ^ ".0" end

(*A call of a function that may call this one again.*)
and note_call (st: st) c =
  (case Inttab.lookup (! Analysis.groups) (code_id c) of
    SOME (g, true) => if g = #group st andalso not (! (#frame st)) then #polls st := true else ()
  | _ => ())

(*Gives a name to a value that b uses.*)
and define st v x b line =
  if #rep v = RU then (case x of T _ => [] | _ => [Do (x, line)])
  else
    (case x of
      Raise _ => [Do (x, line)]
    | _ =>
        let val x' = if ! (#frame st) andalso is_root v andalso crosses v b then keep st x else x
        in [Let (name_var st v, x', line)] end)

(*Evaluates for the effect only.*)
and effect st live e line =
  let
    val natural =
      (case e of
        XCall (c, _, _) => code_ret c
      | XArg (p, _) => param_ret p
      | XPrim (n, ty, _) => #ret (Analysis.prim_info (n, ty))
      | XApp _ => RV
      | XSel _ => RV
      | _ => RU);
    val (s, x) = value st live e natural;
  in
    (case x of
      T _ => s
    | Raise _ => s @ [Do (x, line)]
    | _ => if natural = RU then s @ [Do (x, line)] else s @ [Let ("_", x, line)])
  end

(*Arguments, from left to right.*)
and args st live (es: (cx * rep) list) : bs list * bx list =
  let
    val s0 = if args_cross (map #1 es) live then open_for_args st live (map #1 es) else [];
    val depth = ! (#depth st);
    fun go i [] _ stmts xs = (stmts, rev xs)
      | go i ((e, want) :: rest) prior stmts xs =
          let
            val live' = union prior (union live (union_all (map (fv o #1) rest)));
            val (s, x) = value st live' e want;
            (*what was not evaluated yet has to come before the statements, also before those of a block that gets a name*)
            val (binds, xs') =
              if null s andalso not (is_block x) then ([], xs)
              else
                fold_rev (fn y => fn (bs, ys) =>
                  if is_text y then (bs, y :: ys)
                  else let val t = fresh_name st "t" in (bs @ [Let (t, y, 0)], T t :: ys) end) xs ([], []);
            val collects = exists (gcs o #1) rest;
            val root = want = RV andalso (case e of XVar _ => false | _ => not (is_text x) andalso not (Simp.atom e));
            val (s', x') =
              if is_block x then
                let val t = fresh_name st "t"
                in ([Let (t, if collects andalso root andalso ! (#frame st) then keep st x else x, 0)], T t) end
              else if collects andalso root then
                (if ! (#frame st) then ([], keep st x) else raise Error ("no frame in " ^ code_name (#code st), code_loc (#code st)))
              else ([], x);
            val prior' = (case e of XVar v => add v prior | _ => prior);
          in go (i + 1) rest prior' (stmts @ binds @ s @ s') (x' :: xs') end;
    val r = go 0 es Inttab.empty s0 [];
    val _ = #depth st := depth;
  in r end

(*A block of its own.*)
and block st live e want : bs list =
  scoped st (fn () =>
    let
      val prior = ! (#frame st);
      val (s, x) = value st live e want;
      val opened = ! (#frame st) andalso not prior;
    in
      (case x of
        Raise _ => s @ [Do (x, 0)]
      | T "()" => if opened then s @ [back ()] else s @ (if want = RU andalso not (null s) then [] else [Val x])
      | _ =>
          if not opened then s @ [Val x]
          else if want = RU then s @ [Do (x, 0), back ()]
          else s @ [Val (leave x)])
    end)

(*body: how to go on with a clause*)
and match st live es (cs: clause list) k l body =
  let
    val (s, xs) = args st live (map (fn e => (e, RV)) es);
    fun gen_id e = (case value st live e RV of ([], x) => x | _ => raise Error ("exception in a pattern", l));
    val complete = exhaustive (map #pats cs);
    val unused = (fn _: var => false);
    (*the tag of a value is read once if several clauses look at it*)
    val all_tests = scoped st (fn () => maps (fn {pats, ...} => maps #1 (map2 (pattern st unused gen_id) pats (map (fn x => (x, x)) xs))) (if complete then #1 (split_last cs) else cs));
    fun tag_test (Op ("==", Meth (T x, "tag", _), c)) = SOME (x, false, c)
      | tag_test (Meth (T x, "is", [c, _])) = SOME (x, true, c)
      | tag_test _ = NONE;
    val tagged = map_filter tag_test all_tests;
    val tags = distinct (op =) (map #1 tagged) |> map_filter (fn x =>
      let val ts = filter (fn t => #1 t = x) tagged in
        if length ts < 2 then NONE else SOME (x, (fresh_name st "tag", exists #2 ts))
      end);
    val s = s @ map (fn (x, (n, may_be_plain)) => Let (n, Meth (T x, if may_be_plain then "kind" else "tag", [memory]), 0)) tags;
    fun with_tag test =
      (case tag_test test of
        SOME (x, _, c) => (case AList.lookup (op =) tags x of SOME (n, _) => Op ("==", T n, c) | NONE => test)
      | NONE => test);
    fun fallthrough () =
      (case k of
        Match_Fail => Raise (Call ("match_failure", [T (Static.location l), mvm], false))
      | Bind_Fail => Raise (Call ("bind_failure", [T (Static.location l), mvm], false))
      | Reraise => Raise (Call ("reraise", [hd xs], false)));
    fun clauses [] = [Do (fallthrough (), 0)]
      | clauses ({pats, body = b, line} :: rest) =
          scoped st (fn () =>
            let
              val occ = Simp.count_occs b;
              fun used (v: var) = Inttab.defined occ (#id v);
              val rs = map2 (pattern st used gen_id) pats (map (fn x => (x, x)) xs);
              val tests = if complete andalso null rest then [] else map with_tag (maps #1 rs);
              fun binds () = maps (fn (v, x) => define st v x b line) (maps #2 rs);
            in
              (case find_clause tests of
                NONE => binds () @ body b
              | SOME c =>
                  let val b1 = scoped st (fn () => binds () @ body b)
                  in [Val (If (c, b1, clauses rest))] end)
            end);
  in
    (case clauses cs of
      [Val (e as If _)] => (s, e)
    | b => (s, If (T "true", b, [])))
  end;


(* what a function answers *)

(*The end of a function.*)
fun tail (st: st) e : bs list =
  let
    val none = Inttab.empty;
    val ret = code_ret (#code st);
    val loop = #looping st;
    fun finish s x =
      (case x of
        Raise _ => s @ [Do (x, 0)]
      | _ =>
          let val framed = ! (#frame st) in
            if ret = RU then
              s @ (if is_text x then [] else [Do (x, 0)]) @ (if framed then [back ()] else []) @ (if loop then [Return] else [])
            else
              let val x' = if framed then leave x else x
              in s @ [if loop then Ret x' else Val x'] end
          end);
    (*frames are left before the last call, which does not need them*)
    fun last s x =
      if ! (#frame st) then
        (case x of
          Call (f, xs, fails) =>
            if String.isPrefix "keep" f then finish s x
            else if forall is_text xs then s @ [back ()] @ [if loop then Ret x else Val x]
            else
              let
                val (bs, xs') = fold_map (fn y => fn bs =>
                  if is_text y then (y, bs) else let val t = fresh_name st "t" in (T t, bs @ [Let (t, y, 0)]) end) xs [];
              in s @ xs' @ [back (), if loop then Ret (Call (f, bs, fails)) else Val (Call (f, bs, fails))] end
        | _ => finish s x)
      else finish s x;
    fun branch e = scoped st (fn () => tail st e);
    fun branches s x = s @ [if loop then Do (x, 0) else Val x];
  in
    (case e of
      XLet (v, a, b, line) =>
        let
          val (s1, x) = value st (remove v (fv b)) a (#rep v);
          val s2 = define st v x b line;
        in s1 @ s2 @ tail st b end
    | XSeq (a, b, line) =>
        let val s1 = effect st (fv b) a line
        in s1 @ tail st b end
    | XIf (a, b, c, _) =>
        if ret = RB andalso (case (b, c) of (XBool _, _) => true | (_, XBool _) => true | _ => false) andalso not (is_self st b) andalso not (is_self st c)
        then let val (s, x) = value st none e ret in finish s x end
        else
          (case (a, c) of
            (XIs (XVar v, _, _, _), XIf (XIs (XVar w, _, _, _), _, _, _)) =>
              if eq_var (v, w) andalso is_none (! (#code_words st)) then
                let
                  val name = fresh_name st "c";
                  val _ = #code_words st := SOME (v, name);
                  val (s, x) = value st (union (fv b) (fv c)) a RB;
                  val r = branches (Let (name, Call ("code_of", [T (name_var st v), memory], false), 0) :: s) (If (x, branch b, branch c));
                  val _ = #code_words st := NONE;
                in r end
              else let val (s, x) = value st (union (fv b) (fv c)) a RB in branches s (If (x, branch b, branch c)) end
          | _ => let val (s, x) = value st (union (fv b) (fv c)) a RB in branches s (If (x, branch b, branch c)) end)
    | XMatch (es, cs, k, l) =>
        let
          val (s, x) = match st none es cs k l (fn b => tail st b);
        in
          (case x of
            If (T "true", b, []) => s @ b
          | _ => branches s x)
        end
    | XCall (c, i, es) =>
        if #looping st andalso code_id c = code_id (#code st) andalso is_own i then again st es
        else
          let val (s, x) = value st none e ret in last s x end
    | XApp _ => let val (s, x) = value st none e ret in last s x end
    | XArg _ => let val (s, x) = value st none e ret in last s x end
    | _ => let val (s, x) = value st none e ret in finish s x end)
  end

and is_own i = (case i of NONE => true | SOME IK => true | _ => false)

and is_self (st: st) e =
  (case e of
    XCall (c, i, _) => code_id c = code_id (#code st) andalso is_own i
  | XLet (_, _, b, _) => is_self st b
  | XSeq (_, b, _) => is_self st b
  | XIf (_, b, c, _) => is_self st b orelse is_self st c
  | XMatch (_, cs, _, _) => exists (is_self st o #body) cs
  | _ => false)

(*The function starts again with other arguments.*)
and again st es =
  let
    val params = code_params (#code st);
    val (same, pairs) = filter (Unused.is_used o #1) (params ~~ es) |> List.partition (fn (v, e) => (case e of XVar w => eq_var (v, w) | _ => false));
    val live = fold (add o #1) same Inttab.empty;  (*needed in the next round*)
    val changed = map #1 pairs;
    val framed = ! (#frame st);
    val (s, xs) = args st live (map (fn (v, e) => (e, #rep v)) pairs);
    fun uses v e = Inttab.defined (Simp.count_occs e) (#id v);
    (*a parameter gets its new value when nothing needs the old one any more*)
    fun assign [] = ([], [])
      | assign ((v: var, e, x) :: rest) =
          let val (now, later) = assign rest in
            if #rep v = RU then (case x of T _ => (now, later) | _ => (Do (x, 0) :: now, later))
            else if exists (fn (_, e', _) => uses v e') rest then
              let val t = fresh_name st "t"
              in (Let (t, x, 0) :: now, Set (name_var st v, T t) :: later) end
            else (Set (name_var st v, x) :: now, later)
          end;
    val (now, later) = assign (map2 (fn (v, e) => fn x => (v, e, x)) pairs xs);
    val _ = if ! (#frame st) then () else #polls st := true;
  in s @ now @ later @ (if ! (#frame st) then [back ()] else []) @ [Continue] end;


(* functions *)

fun rep_text RV = "V" | rep_text RB = "bool" | rep_text RU = "()";

fun effects ({fails, os, ...}: Analysis.props) = (if os then " needs { Os }" else "") ^ (if fails then " fails { Ex }" else "");

fun generics c = (case code_owner c of NONE => "" | SOME f => "<K: " ^ fctor_name f ^ ".ARG>");

fun new_state c looping : st =
 {code = c, names = Unsynchronized.ref Inttab.empty, used = Unsynchronized.ref Symtab.empty, frame = Unsynchronized.ref false,
  depth = Unsynchronized.ref 0, polls = Unsynchronized.ref false, looping = looping,
  group = (case Inttab.lookup (! Analysis.groups) (code_id c) of SOME (g, _) => g | NONE => ~1), handlers = Unsynchronized.ref 0,
  code_words = Unsynchronized.ref NONE};

(*Small functions that only call others like them.*)
fun is_tiny c =
  let
    exception No;
    fun cyclic c = (case Inttab.lookup (! Analysis.groups) (code_id c) of SOME (_, b) => b | NONE => true);
    fun check c = if cyclic c orelse size_cx (code_body c) > 20 then raise No else go (code_body c) ()
    and go e () =
      (case e of
        XCall (d, _, es) => (check d; fold go es ())
      | XApp _ => raise No | XHandle _ => raise No | XWhile _ => raise No | XRaise _ => raise No
      | XMatch _ => raise No
      | _ => fold_cx go e ());
  in (check c; true) handle No => false end;

(*A recursive function is often called where there is nothing to do: for the leaves of a tree, or an empty list. It gets a head
that answers what needs no call, and saves no registers for that; the rest is another function.*)
fun is_recursive c = (case Inttab.lookup (! Analysis.groups) (code_id c) of SOME (_, b) => b | NONE => false);

fun is_quick e =
  (case e of
    T _ => true
  | Op (_, a, b) => is_quick a andalso is_quick b
  | Not a => is_quick a
  | Meth (a, m, _) => member (op =) ["a", "tag", "kind", "is", "ptr", "b"] m andalso is_quick a
  | Call (f, es, _) => member (op =) ["vbool", "exn_id", "exn0"] f andalso forall is_quick es
  | Raise a => is_quick a
  | _ => false);

fun quick_part call stmts =
  let
    val rest = [Val call];
    fun is_rest b = (b = rest);
    fun answer b =
      (case split_last b of
        (bs, Val x) => bs @ [Ret x]
      | _ => b);
    fun branch c a b =
      if is_rest a andalso is_rest b then rest
      else if is_rest a then
        (case b of
          Do (If (c', a', []), _) :: b' => if a' = answer rest then Do (If (Op ("||", c, c'), a', []), 0) :: b' else Do (If (c, answer a, []), 0) :: b
        | _ => Do (If (c, answer a, []), 0) :: b)
      else Do (If (c, answer a, []), 0) :: b;
    fun go stmts =
      (case stmts of
        [Val (If (c, a, b))] => if is_quick c then branch c (go a) (go b) else rest
      | [Do (If (c, a, b), _)] => if is_quick c then branch c (go a) (go b) else rest
      | [Val x] => if is_quick x then [Val x] else rest
      | [Ret x] => if is_quick x then [Val x] else rest
      | [Do (Raise x, _)] => if is_quick x then stmts else rest
      | Let (n, x, l) :: b =>
          if is_quick x then let val b' = go b in if is_rest b' then rest else Let (n, x, l) :: b' end else rest
      | _ => rest);
    val b = go stmts;
    fun calls_rest b = exists (fn Ret x => x = call | Val x => x = call | Do (If (_, a, b), _) => calls_rest a orelse calls_rest b | _ => false) b;
  in if calls_rest b andalso not (is_rest b) then SOME b else NONE end;

(*The memory is looked up before the first statement that needs it.*)
local

fun in_bx e =
  e = memory orelse
  (case e of
    Call (_, es, _) => exists in_bx es
  | Meth (x, _, es) => in_bx x orelse exists in_bx es
  | Op (_, a, b) => in_bx a orelse in_bx b
  | Not a => in_bx a
  | If (c, a, b) => in_bx c orelse exists in_bs a orelse exists in_bs b
  | Try (a, b) => exists in_bs a orelse exists in_bs b
  | Arr es => exists in_bx es
  | Raise a => in_bx a
  | With (_, a, b) => in_bx a orelse in_bx b
  | T _ => false)
and in_bs b =
  (case b of
    Let (_, x, _) => in_bx x | Set (_, x) => in_bx x | Do (x, _) => in_bx x | Val x => in_bx x | Ret x => in_bx x
  | Loop b => exists in_bs b
  | _ => false);

in

fun with_memory b =
  let val (before, after) = chop_prefix (not o in_bs) b
  in if null after then b else before @ [Let ("mem", Call ("whole", [T "vm.mem"], false), 0)] @ after end;

end;

(*The lines of a function.*)

(* nothing may get lost *)

(*What is called, raised, handled, compared or changed, with how often. Calls of unknown functions are all the same here.*)
fun count name =
  let
    (*two ways to write the same, which depend on constants among the arguments*)
    val same = [("!=", "=="), ("Int.eq", "=="), ("set", "store_word")];
    val name' = if String.isPrefix "ap_" name orelse String.isPrefix "look_ap_" name then "an unknown function" else the_default name (AList.lookup (op =) same name);
  in Symtab.map_default (name', 0) (fn n => n + 1) end;

(*A primitive has the name that it gets for such arguments: some have another one for constants.*)
fun prim_text n ty es =
  let
    fun text e =
      (case e of
        XInt n => Static.int n
      | XChr n => char_text n
      | XWord n => "word(" ^ string_of_int n ^ ")"
      | XBool b => if b then "true" else "false"
      | XCon0 c => q (#name c)
      | _ => "x");
  in
    (case #gen (Analysis.prim_info (n, ty)) (map (T o text) es) of
      Call (f, _, _) => SOME f
    | Op (f, _, _) => SOME f
    | _ => NONE)
  end;

fun in_source owner e =
  let
    (*clauses behind one that always fits are never reached*)
    fun reached [] = []
      | reached ({pats, body, ...} :: rest) = body :: (if forall irrefutable pats then [] else reached rest);
  in
    (case e of
      XCall (c, i, _) => count (code_text c i)
    | XArg (Param {name, ...}, _) => count (q (fctor_name (the owner)) ^ ".arg_" ^ name ^ "<K>")
    | XApp _ => count "ap_"
    | XRaise _ => count "raise"
    | XSet _ => count "set_g"
    | XHandle (a, _, _) => if Analysis.can_fail a then count "handle" else I
    | XMatch (_, cs, _, _) => if exhaustive (map #pats cs) then I else count "raise"
    | XPrim (n, ty, es) => (case prim_text n ty es of SOME f => count f | NONE => I)
    | _ => I) #>
    (case e of
      XHandle (a, _, b) => in_source owner a #> (if Analysis.can_fail a then in_source owner b else I)
    | XMatch (es, cs, _, _) => fold (in_source owner) es #> fold (in_source owner) (reached cs)
    | _ => fold_cx (in_source owner) e)
  end;

fun in_value x =
  (case x of
    T _ => I
  | Call (f, es, _) => count f #> fold in_value es
  | Meth (x, _, es) => in_value x #> fold in_value es
  | Op (f, a, b) => count f #> in_value a #> in_value b
  | Not a => in_value a
  | If (a, b, c) => in_value a #> fold in_statement b #> fold in_statement c
  | Try (a, b) => count "handle" #> fold in_statement a #> fold in_statement b
  | Arr es => fold in_value es
  | Raise a => count "raise" #> in_value a
  | With (_, a, b) => in_value a #> in_value b)
and in_statement s =
  (case s of
    Let (_, x, _) => in_value x
  | Set (_, x) => in_value x
  | Do (x, _) => in_value x
  | Val x => in_value x
  | Ret x => in_value x
  | Continue => count "continue"
  | Loop b => fold in_statement b
  | _ => I);

(*All of it, for the report at the end.*)
val sources = Unsynchronized.ref (Symtab.empty: int Symtab.table);
val outputs = Unsynchronized.ref (Symtab.empty: int Symtab.table);
fun add_up table = Unsynchronized.change table o Symtab.fold (fn (x, n) => Symtab.map_default (x, 0) (fn m => m + n));

(*A part of the source can come twice in the output, but never less often than in the source.*)
fun check_complete c stmts =
  let
    val output = fold in_statement stmts Symtab.empty;
    val _ = add_up outputs output;
    val source = in_source (code_owner c) (code_body c) Symtab.empty;
    val _ = add_up sources source;
    fun often x = the_default 0 (Symtab.lookup output x);
    val self = code_text c (case code_owner c of SOME _ => SOME IK | NONE => NONE);
    val lost = Symtab.fold (fn (x, n) => if often x + (if x = self then often "continue" else 0) < n then cons (x, n, often x) else I) source [];
  in
    (case lost of
      [] => ()
    | (x, n, m) :: _ => raise Error (code_name c ^ " loses " ^ x ^ ": " ^ string_of_int n ^ " times in the source, " ^ string_of_int m ^ " times in the output", code_loc c))
  end;

fun report () =
  let
    fun sum table p = Symtab.fold (fn (x, n) => if p x then fn m => m + n else I) (! table) 0;
    fun line text p = text ^ ": " ^ string_of_int (sum sources p) ^ " in the source, " ^ string_of_int (sum outputs p) ^ " in the output";
    val others = member (op =) ["raise", "handle", "set_g", "==", "continue"];
    (*what the output has more: parts that come twice, the runtime's own functions*)
    fun in_source_too p x = p x andalso Symtab.defined (! sources) x;
  in
    [line "calls" (in_source_too (not o others)) ^ ", and " ^ string_of_int (sum outputs (fn x => x = "continue")) ^ " that go back to the start of their function",
      line "raises, and matches that can fail" (fn x => x = "raise"),
      line "handlers" (fn x => x = "handle"), line "settings of values" (fn x => x = "set_g")]
  end;

fun function c =
  let
    val _ = enter_scope (code_name c);
    val body = code_body c;
    val probe = new_state c false;
    val looping = is_self probe body;
    val params = code_params c;
    val params' = filter (fn v => #rep v <> RU) params;
    fun make () =
      let
        val st = new_state c looping;
        val names = map (name_var st) params';
        val _ = opened := false;
        val stmts = tail st body;
      in (st, names, stmts) end;
    val may_be_quiet = (case code_owner c of SOME f => Analysis.fctor_collects f andalso Analysis.can_gc body | NONE => false);
    val quiet_opens =
      if may_be_quiet then
        let
          val _ = Analysis.quiet := true;
          val _ = make ();
          val _ = Analysis.quiet := false;
        in ! opened end
      else true;
    val _ = conditional := not quiet_opens;
    val (st, names, stmts) = make ();
    val _ = conditional := false;
    val _ = check_complete c stmts;
    val props = Analysis.code_props c;
    val roots = filter is_root params';
    val poll =
      if ! (#polls st) andalso #alloc props andalso (Analysis.is_endless c orelse Analysis.in_bulk body) then
        let val look = Call (arity "poll" (length roots), map (T o name_var st) roots @ [mvm], false) in
          if #fails props then [Do (If (look, [Do (Raise (Call ("interrupted", [mvm], false)), 0)], []), 0)] else [Let ("_", look, 0)]
        end
      else [];
    val changed = if looping then changed_params c else [];
    val quick = if code_ret c <> RU andalso is_recursive c then quick_part (Call (q (code_name c) ^ "_rest" ^ (case code_owner c of SOME _ => "<K>" | NONE => ""), map T names @ [mvm], #fails props)) stmts else NONE;
    fun head_line name =
      (if is_tiny c then "@inline(always) " else "") ^ "pub fn " ^ name ^ generics c ^ "(" ^
      commas (map2 (fn n => fn v => n ^ ": " ^ rep_text (#rep v)) names params' @ ["mut vm: VM"]) ^ ")" ^
      (case code_ret c of RU => "" | r => " -> " ^ rep_text r) ^ effects props ^ " {";
    val copies = map (fn v => Let (name_var st v, T (name_var st v), 0)) (filter (fn v => #rep v <> RU) changed);
    (*Blood wants a way out of a loop that has none*)
    fun leaves b =
      exists (fn Ret _ => true | Return => true | Do (If (_, a, b), _) => leaves a orelse leaves b | Val (If (_, a, b)) => leaves a orelse leaves b | _ => false) b;
    val way_out =
      if not looping orelse leaves stmts then []
      else [Do (If (T "NEVER", [(case code_ret c of RU => Return | RB => Ret (T "false") | RV => Ret (T "unit"))], []), 0)];
    val stmts' = if looping then copies @ [Loop (poll @ way_out @ stmts)] else poll @ stmts;
  in
    (case quick of
      SOME b => head_line (code_name c) :: block_lines c (with_memory b) @ ["}", "@inline(never) " ^ head_line (code_name c ^ "_rest")]
    | NONE => [head_line (code_name c)]) @ block_lines c (with_memory stmts') @ ["}"]
  end

and changed_params c =
  let
    val params = code_params c;
    fun go e acc =
      (case e of
        XCall (d, i, es) =>
          if code_id d = code_id c andalso is_own i then
            fold (fn (v, e) => (case e of XVar w => if eq_var (v, w) then I else insert eq_var v | _ => insert eq_var v)) (filter (Unused.is_used o #1) (params ~~ es)) acc
          else acc
      | XLet (_, _, b, _) => go b acc
      | XSeq (_, b, _) => go b acc
      | XIf (_, b, c, _) => acc |> go b |> go c
      | XMatch (_, cs, _, _) => fold (go o #body) cs acc
      | _ => acc);
    val vs = go (code_body c) [];
  in filter (fn v => exists (fn w => eq_var (v, w)) vs) params end

(*A call at the end of a function needs no stack in ML, and there are searches that rely on this. Blood makes a jump of a call that
  can fail only if it is the last expression of the function itself or has a `return`: at the end of a branch the function would keep
  its frame. So such calls get a `return`.*)
and returns c branch b =
  let
    val none = (code_ret c = RU);  (*no answer: then the call is a statement*)
    fun both (x, y) = (returns c true x, returns c true y);
  in
    (case try split_last b of
      SOME (bs, Val (If (t, x, y))) => let val (x', y') = both (x, y) in bs @ [Val (If (t, x', y'))] end
    | SOME (bs, Do (If (t, x, y), 0)) => let val (x', y') = both (x, y) in bs @ [Do (If (t, x', y'), 0)] end
    | SOME (bs, Loop b') => bs @ [Loop (returns c true b')]
    | SOME (bs, Val (x as Call (_, _, true))) => if branch then bs @ [Ret x] else b
    | SOME (bs, Do (x as Call (_, _, true), 0)) => if branch andalso none then bs @ [Ret x] else b
    | SOME (bs, Return) =>
        (case try split_last bs of
          SOME (bs', Do (x as Call (_, _, true), 0)) => if none then bs' @ [Ret x] else b
        | _ => b)
    | _ => b)
  end

and block_lines c b = Blood.block 4 (returns c false b);

end;
