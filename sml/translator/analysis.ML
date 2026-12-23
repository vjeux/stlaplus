(*  Title:      analysis.ML

What a function can do: raise an exception, call the system, allocate, collect garbage.
*)

structure Analysis =
struct

open Core;

type props = {fails: bool, os: bool, alloc: bool, gc: bool};
val none: props = {fails = false, os = false, alloc = false, gc = false};
val any: props = {fails = true, os = true, alloc = true, gc = true};

val props = Unsynchronized.ref (Inttab.empty: props Inttab.table);        (*by code*)
val groups = Unsynchronized.ref (Inttab.empty: (int * bool) Inttab.table);   (*functions that call each other: number, whether it is a cycle*)

(*For each argument of a functor the functions that stand for it.*)
val impls = Unsynchronized.ref (Symtab.empty: code list Symtab.table);
fun param_key (Param {fctor, path, ...}) = string_of_int fctor ^ " " ^ path;

fun code_props c = the_default none (Inttab.lookup (! props) (code_id c));
fun join (p: props) (q: props) : props =
  {fails = #fails p orelse #fails q, os = #os p orelse #os q, alloc = #alloc p orelse #alloc q, gc = #gc p orelse #gc q};
fun param_props p = fold (join o code_props) (Symtab.lookup_list (! impls) (param_key p)) none;

(*memo of the information about primitives*)
val prim_infos = Unsynchronized.ref (Symtab.empty: Prim.info Symtab.table);
fun prim_info (n, ty) =
  let val key = Program.prim_key n ty ^ (case ty of Dump.TFun (Dump.TRec ((_, a) :: _), _) => " " ^ Elab.ty_desc a | _ => "") in
    (case Symtab.lookup (! prim_infos) key of
      SOME i => i
    | NONE => let val i = Prim.info (n, ty) in Unsynchronized.change prim_infos (Symtab.update (key, i)); i end)
  end;

fun can_fail e =
  (case e of
    XRaise _ => true
  | XApp _ => true
  | XMatch (es, cs, _, _) =>
      not (exhaustive (map #pats cs)) orelse exists can_fail es orelse exists (can_fail o #body) cs
  | XHandle (a, _, b) => can_fail a andalso can_fail b
  | XCall (c, _, es) => #fails (code_props c) orelse exists can_fail es
  | XArg (p, es) => #fails (param_props p) orelse exists can_fail es
  | XPrim (n, ty, es) => #fails (prim_info (n, ty)) orelse exists can_fail es
  | _ => fold_cx (fn e => fn b => b orelse can_fail e) e false);

fun can_alloc e =
  (case e of
    XApp _ => true | XRaise _ => true | XCon _ => true | XTuple _ => true | XList _ => true | XLarge _ => true | XReal _ => true
  | XExnId _ => true | XExn _ => true
  | XFun (_, _, _, _ :: _) => true
  | XMatch (es, cs, _, _) =>
      not (exhaustive (map #pats cs)) orelse exists can_alloc es orelse exists (can_alloc o #body) cs
  | XCall (c, _, es) => #alloc (code_props c) orelse exists can_alloc es
  | XArg (p, es) => #alloc (param_props p) orelse exists can_alloc es
  | XPrim (n, ty, es) => #alloc (prim_info (n, ty)) orelse exists can_alloc es
  | _ => fold_cx (fn e => fn b => b orelse can_alloc e) e false);

fun can_os e =
  (case e of
    XApp _ => true
  | XCall (c, _, es) => #os (code_props c) orelse exists can_os es
  | XArg (p, es) => #os (param_props p) orelse exists can_os es
  | XPrim (n, ty, es) => #os (prim_info (n, ty)) orelse exists can_os es
  | _ => fold_cx (fn e => fn b => b orelse can_os e) e false);

(*Some arguments of a functor collect garbage and others do not. This asks for the case that they do not.*)
val quiet = Unsynchronized.ref false;
val quiet_gc = Unsynchronized.ref (Inttab.empty: bool Inttab.table);   (*functions of functors*)

fun call_gc c i =
  if ! quiet andalso (case i of SOME IK => true | _ => false) then the_default false (Inttab.lookup (! quiet_gc) (code_id c))
  else #gc (code_props c);
fun arg_gc p = not (! quiet) andalso #gc (param_props p);

fun can_gc e =
  (case e of
    XApp _ => true
  | XWhile _ => true
  | XPrim (n, _, es) => Prim.may_collect n orelse exists can_gc es
  | XCall (c, i, es) => call_gc c i orelse exists can_gc es
  | XArg (p, es) => arg_gc p orelse exists can_gc es
  | _ => fold_cx (fn e => fn b => b orelse can_gc e) e false);

(*Expressions that are only there as identities of exceptions count too.*)
fun callees e =
  let
    fun go e acc =
      (case e of
        XCall (c, _, es) => fold go es (code_id c :: acc)
      | XArg (p, es) => fold go es (map code_id (Symtab.lookup_list (! impls) (param_key p)) @ acc)
      | _ => fold_cx go e acc);
  in distinct (op =) (go e []) end;

(*Repeats until nothing changes. A function is looked at again when one that it calls has changed.*)
fun fixpoint codes update =
  let
    val callers = fold (fn c => fold (fn d => Inttab.map_default (d, []) (cons c)) (callees (code_body c))) codes Inttab.empty;
    fun step [] = ()
      | step work =
          let
            val changed = filter (fn c =>
              let
                val old = code_props c;
                val new = update c old;
              in if new = old then false else (Unsynchronized.change props (Inttab.update (code_id c, new)); true) end) work;
            val next = maps (fn c => Inttab.lookup_list callers (code_id c)) changed;
          in step (distinct (eq_fst (op =)) (map (fn c => (code_id c, c)) next) |> map #2) end;
    (*faster than distinct on long lists*)
    fun unique cs = Inttab.fold (cons o #2) (fold (fn c => Inttab.update (code_id c, c)) cs Inttab.empty) [];
    fun run [] = ()
      | run work =
          let
            val changed = filter (fn c =>
              let
                val old = code_props c;
                val new = update c old;
              in if new = old then false else (Unsynchronized.change props (Inttab.update (code_id c, new)); true) end) work;
          in run (unique (maps (fn c => Inttab.lookup_list callers (code_id c)) changed)) end;
  in run codes end;

fun analyze codes =
  let
    val _ = fixpoint codes (fn c => fn {fails, os, alloc, gc} =>
      let val e = code_body c
      in {fails = fails orelse can_fail e, os = os orelse can_os e, alloc = alloc orelse can_alloc e, gc = gc} end);
    (*cycles*)
    val known = Inttab.make_set (map code_id codes);
    val edges = map (fn c => (code_id c, filter (Inttab.defined known) (callees (code_body c)))) codes;
    val graph =
      Int_Graph.empty
      |> fold (fn (n, _) => Int_Graph.new_node (n, ())) edges
      |> fold (fn (n, ms) => fold (fn m => Int_Graph.add_edge (n, m)) ms) edges;
    val _ = Int_Graph.strong_conn graph |> map_index I |> List.app (fn (i, ns) =>
      let val cyc = (case ns of [n] => member (op =) (the (AList.lookup (op =) [(n, Int_Graph.immediate_succs graph n)] n)) n | _ => true)
      in List.app (fn n => Unsynchronized.change groups (Inttab.update (n, (i, cyc)))) ns end);
    val _ = fixpoint codes (fn c => fn {fails, os, alloc, gc} =>
      let
        val e = code_body c;
        val cyc = (case Inttab.lookup (! groups) (code_id c) of SOME (_, b) => b | NONE => false);
      in {fails = fails, os = os, alloc = alloc, gc = gc orelse alloc andalso cyc orelse can_gc e} end);
    (*the same for functions of functors in the quiet case*)
    val inner = filter (is_some o code_owner) codes;
    fun again () =
      let
        val changed = inner |> map_filter (fn c =>
          if the_default false (Inttab.lookup (! quiet_gc) (code_id c)) then NONE
          else
            let val cyc = (case Inttab.lookup (! groups) (code_id c) of SOME (_, b) => b | NONE => false)
            in if #alloc (code_props c) andalso cyc orelse can_gc (code_body c) then SOME (code_id c) else NONE end);
        val _ = List.app (fn i => Unsynchronized.change quiet_gc (Inttab.update (i, true))) changed;
      in if null changed then () else again () end;
    val _ = quiet := true;
    val _ = again ();
    val _ = quiet := false;
  in () end;

(*Whether some instance of a functor gets functions that collect garbage.*)
fun fctor_collects f = exists (fn p => #gc (param_props p)) (fctor_params f);

end;
