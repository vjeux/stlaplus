(*  Title:      gen.ML

Functions of the core language become functions of Blood. Values that are still needed after a call that may collect
garbage are saved in a frame of the second stack, which is opened as late as possible.
*)

structure Gen =
struct

open Core Blood;

val vm = T "vm";
val mvm = T "mut vm";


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

(*The code word of a closure.*)
fun code_word c i k =
  (case (code_owner c, i) of
    (NONE, _) => q (code_name c) ^ "_c" ^ given_suffix k
  | (SOME f, SOME i) => q (fctor_name f) ^ ".code<" ^ type_text i ^ ">(" ^ string_of_int (closure_index f c k) ^ ")"
  | _ => raise Error ("instance of " ^ code_name c, code_loc c));
(*A closure without values.*)
fun code_value c i =
  (case (code_owner c, i) of
    (NONE, _) => q (code_name c) ^ "_f"
  | (SOME f, SOME i) => q (fctor_name f) ^ ".fun_<" ^ type_text i ^ ">(" ^ string_of_int (closure_index f c 0) ^ ")"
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
fun ap_text ns = (Unsynchronized.change ap_shapes (Symtab.update (shape_text ns, ns)); note_shape ns; "ap_" ^ shape_text ns);


fun call_shape es = map (fn XTuple es => length es | XUnit => 0 | _ => 1) es;

(*Traits have no functions that use the system: an argument of a functor that does so is called as a value.*)
fun as_closure (p as Param {ty, ...}) es =
  let
    fun group [] es = if null es then [] else raise Fail "as_closure"
      | group (ty :: tys) es =
          if is_unit ty then XUnit :: group tys es
          else
            let val (now, later) = chop (ty_size ty) es
            in (case now of [e] => e | _ => XTuple now) :: group tys later end;
  in XApp (XParam p, group (#1 (strip_fun ty)) es) end;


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
  handlers: int Unsynchronized.ref};

val reserved = Symtab.make_set ["h", "v", "vm", "sf"];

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

fun slot_at d = "sf + " ^ string_of_int d;

(*Frames of a function that only needs them if the functions given to its functor collect garbage.*)
val conditional = Unsynchronized.ref false;
val opened = Unsynchronized.ref false;

fun keep (st: st) x =
  let val d = ! (#depth st) in
    #depth st := d + 1;
    if ! conditional then Call ("keep_if", [T "K.collects()", x, T (slot_at d), mvm], false)
    else Call ("keep", [x, T (slot_at d), mvm], false)
  end;

(*Opens a frame with everything that is needed from here on.*)
fun open_frame (st: st) (live: vset) =
  if ! (#frame st) then []
  else
    let
      val vs = map #2 (Inttab.dest live);
      val names = sort_strings (map (name_var st) vs);
      val n = length names;
    in
      #frame st := true;
      #depth st := n;
      opened := true;
      [Let ("sf",
        if ! conditional then Call (arity "enter_if" n, T "K.collects()" :: map T names @ [mvm], false)
        else Call (arity "enter" n, map T names @ [mvm], false), 0)]
    end;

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

(*Tests and variables of a pattern for the value x.*)
fun pattern (st: st) used gen_id p x =
  let
    fun field i = Meth (x, "a", [T (string_of_int i), vm]);
    fun fields ps =
      let val rs = map_index (fn (i, p) => pattern st used gen_id p (field i)) ps
      in (maps #1 rs, maps #2 rs) end;
  in
    (case p of
      PWild => ([], [])
    | PVar v => ([], if used v then [(v, x)] else [])
    | PAs (v, p) =>
        let val (ts, bs) = pattern st used gen_id p x
        in (ts, if used v then (v, x) :: bs else bs) end
    | PCon ({name = name0, nullary, nullaries, blocks, ...}, ps, whole) =>
        let val name = q name0 in
        if nullary then ((if nullaries + blocks = 1 then [] else [Op ("==", x, T name)]), [])
        else
          let
            val test =
              if nullaries = 0 andalso blocks = 1 then []
              else if blocks = 1 then [Meth (x, "ptr", [])]
              else if nullaries = 0 then [Op ("==", Meth (x, "tag", [vm]), T name)]
              else [Meth (x, "is", [T name, vm])];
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
          val test = Op ("==", Meth (x, "a", [T "0", vm]), gen_id id);
          val (ts, bs) = (case arg of SOME p => pattern st used gen_id p (field 2) | NONE => ([], []));
        in (test :: ts, bs) end
    | PRef p => pattern st used gen_id p (Call ("get", [x, vm], false)))
  end

and char_text n =
  if n >= 32 andalso n < 127 andalso n <> 39 andalso n <> 92 then "chr('" ^ String.str (Char.chr n) ^ "')"
  else "chr(" ^ string_of_int n ^ ")";


(* expressions *)

fun find_clause conds = (case conds of [] => NONE | c :: cs => SOME (fold (fn d => fn e => Op ("&&", e, d)) cs c));

(*A value: statements that come first, and the expression. live: what is needed later in this function.*)
fun value (st: st) (live: vset) e want : bs list * bx =
  (case e of
    XVar v => ([], if #rep v = RU then conv (T "()") RU want else conv (T (name_var st v)) (#rep v) want)
  | XTop (t, i) => ([], conv (Call ("vm.g", [T (slot_text t i)], false)) RV want)
  | XParam (Param {name, ty, ...}) =>
      ([], conv (Call ("K." ^ name ^ (if is_none (try (fn Dump.TFun _ => ()) ty) then "" else "_v"), [mvm], false)) RV want)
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
  | XSel (i, e) =>
      let val (s, x) = value st live e RV
      in result s (Meth (x, "a", [T (string_of_int i), vm])) RV want end
  | XCon (c, es) =>
      let
        val (s, xs) = args st live (map (rpair RV) es);
        val x =
          (case (#name c, xs) of
            ("cons", [a, b]) => Call ("cons", [a, b, mvm], false)
          | ("SOME", [a]) => Call ("some", [a, mvm], false)
          | ("ref", [a]) => Call ("ref_", [a, mvm], false)
          | (n, _) => Call (arity "con" (length xs), T (q n) :: xs @ [mvm], false));
      in result s x RV want end
  | XTuple es =>
      let val (s, xs) = args st live (map (rpair RV) es)
      in result s (Call (arity "tup" (length xs), xs @ [mvm], false)) RV want end
  | XList es =>
      let val (s, xs) = args st live (map (rpair RV) es)
      in result s (if length xs = 1 then Call ("cons", [hd xs, T "nil", mvm], false) else Call ("list", [Arr xs, mvm], false)) RV want end
  | XFun (c, i, _, []) => ([], T (code_value c i))
  | XFun (c, i, k, es) =>
      let
        val vars = code_params c;
        val (s, xs) = args st live (map (rpair RV) es);
      in (s, Call (arity "closure" (length xs), T (code_word c i k) :: xs @ [mvm], false)) end
  | XExn (i, n, e) =>
      let val (s, xs) = args st live [(i, RV), (e, RV)]
      in result s (Call ("exn_value", [hd xs, T (Static.string n), List.last xs, mvm], false)) RV want end
  | XCall (c, i, es) =>
      let
        val {fails, ...} = Analysis.code_props c;
        val s0 = if Analysis.call_gc c i andalso not (is_empty live) then open_frame st (union live (fv e)) else [];
        val _ = note_call st c;
        val reps = map (fn v: var => #rep v) (code_params c);
        val (s, xs) = args st live (es ~~ reps);
      in result (s0 @ s) (Call (code_text c i, xs @ [mvm], fails)) (code_ret c) want end
  | XArg (p as Param {name, ...}, es) =>
      let
        val {fails, os, ...} = Analysis.param_props p;
        val f =
          (case code_owner (#code st) of
            SOME g => if os then q (fctor_name g) ^ ".arg_" ^ name ^ "<K>" else "K." ^ name
          | NONE => raise Error ("argument of a functor", no_loc));
        val s0 = if Analysis.arg_gc p andalso not (is_empty live) then open_frame st (union live (fv e)) else [];
        val (s, xs) = args st live (map (rpair RV) es);
      in result (s0 @ s) (Call (f, xs @ [mvm], fails orelse os)) (param_ret p) want end
  | XApp (f, es) =>
      let
        val sizes = call_shape es;
        val flat = f :: maps (fn XTuple es => es | XUnit => [] | e => [e]) es;
        val s0 = if not (is_empty live) then open_frame st (union live (fv e)) else [];
        val (s, xs) = args st live (map (rpair RV) flat);
      in result (s0 @ s) (Call (ap_text sizes, xs @ [mvm], true)) RV want end
  | XPrim (n, ty, es) =>
      let
        val {args = reps, ret, gen, ...} = Analysis.prim_info (n, ty);
        val reps = if length reps = length es then reps else raise Error ("primitive " ^ n ^ " with " ^ string_of_int (length es) ^ " arguments", no_loc);
        val s0 = if Prim.may_collect n andalso not (is_empty live) then open_frame st (union live (fv e)) else [];
        val (s, xs) = args st live (es ~~ reps);
      in result (s0 @ s) (gen xs) ret want end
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
        val (s, x) = value st (union live (union (fv b) (fv c))) a RB;
        fun both b1 c1 = If (x, b1, c1);
      in
        (case (b, c) of
          (XBool true, XBool false) => (s, conv x RB want)
        | (XBool false, XBool true) => (s, conv (negate x) RB want)
        | (_, XBool false) =>
            (case scoped st (fn () => value st live b RB) of
              ([], y) => if is_block y then (s, both (block st live b want) [Val (conv (T "false") RB want)]) else (s, conv (Op ("&&", x, y)) RB want)
            | _ => (s, both (block st live b want) [Val (conv (T "false") RB want)]))
        | (XBool true, _) =>
            (case scoped st (fn () => value st live c RB) of
              ([], y) => if is_block y then (s, both [Val (conv (T "true") RB want)] (block st live c want)) else (s, conv (Op ("||", x, y)) RB want)
            | _ => (s, both [Val (conv (T "true") RB want)] (block st live c want)))
        | _ => (s, both (block st live b want) (block st live c want)))
      end
  | XMatch (es, cs, k, l) =>
      let
        val (s, e') = match st live es cs k l (fn b => block st live b want);
      in (s, e') end
  | XRaise (e, l) =>
      (case e of
        XExn (i, n, a) =>
          (case (i, a, case i of XTop (t, _) => is_none (top_owner t) | _ => false) of
            (XTop (t, inst), XUnit, true) =>
              ([], Raise (Call ("exn0", [T (slot_text t inst), T (Static.string n), T (Static.location l), vm], false)))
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
          val s0 = if gcs a andalso not (is_empty live') then open_frame st (union live' (fv a)) else [];
          val h = fresh_name st "h1";
          val body = block st live' a want;
          val handler = scoped st (fn () =>
            let
              val s1 = define st v (Call ("closed", [T "v"], false)) b 0;
            in Set ("vm.sp", T h) :: s1 @ block st live b want end);
        in (s0 @ [Let (h, T "vm.sp", 0)], Try (body, handler)) end
  | XWhile (a, b) =>
      let
        val live' = union live (union (fv a) (fv b));
        val s0 = if is_empty live' then [] else open_frame st live';
        val body = scoped st (fn () =>
          let
            val (s1, x) = value st live' a RB;
            val s2 = effect st live' b 0;
          in Do (Call ("vm.look", [], false), 0) :: s1 @ [Do (If (negate x, [Break], []), 0)] @ s2 end);
      in (s0 @ [Loop body], conv (T "()") RU want) end
  | XSet (t, i, e) =>
      let val (s, x) = value st live e RV
      in (s @ [Do (Call ("vm.set_g", [T (slot_text t i), x], false), 0)], conv (T "()") RU want) end
  | XLam _ => raise Error ("function", no_loc)
  | XFix _ => raise Error ("functions", no_loc))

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
    val s0 = if args_cross (map #1 es) live then open_frame st (union live (union_all (map (fv o #1) es))) else [];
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
      | T "()" => if opened then s @ [Set ("vm.sp", T "sf")] else s @ (if want = RU andalso not (null s) then [] else [Val x])
      | _ =>
          if not opened then s @ [Val x]
          else if want = RU then s @ [Do (x, 0), Set ("vm.sp", T "sf")]
          else s @ [Val (Call ("leave", [x, T "sf", mvm], false))])
    end)

(*body: how to go on with a clause*)
and match st live es (cs: clause list) k l body =
  let
    val (s, xs) = args st live (map (fn e => (e, RV)) es);
    fun gen_id e = (case value st live e RV of ([], x) => x | _ => raise Error ("exception in a pattern", l));
    val complete = exhaustive (map #pats cs);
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
              val rs = map2 (pattern st used gen_id) pats xs;
              val tests = if complete andalso null rest then [] else maps #1 rs;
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
              s @ (if is_text x then [] else [Do (x, 0)]) @ (if framed then [Set ("vm.sp", T "sf")] else []) @ (if loop then [Return] else [])
            else
              let val x' = if framed then Call ("leave", [x, T "sf", mvm], false) else x
              in s @ [if loop then Ret x' else Val x'] end
          end);
    (*frames are left before the last call, which does not need them*)
    fun last s x =
      if ! (#frame st) then
        (case x of
          Call (f, xs, fails) =>
            if String.isPrefix "keep" f then finish s x
            else if forall is_text xs then s @ [Set ("vm.sp", T "sf")] @ [if loop then Ret x else Val x]
            else
              let
                val (bs, xs') = fold_map (fn y => fn bs =>
                  if is_text y then (y, bs) else let val t = fresh_name st "t" in (T t, bs @ [Let (t, y, 0)]) end) xs [];
              in s @ xs' @ [Set ("vm.sp", T "sf"), if loop then Ret (Call (f, bs, fails)) else Val (Call (f, bs, fails))] end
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
          let val (s, x) = value st (union (fv b) (fv c)) a RB
          in branches s (If (x, branch b, branch c)) end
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
    | XArg (p, _) => let val (s, x) = value st none e ret in if #os (Analysis.param_props p) then last s x else finish s x end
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
    val (same, pairs) = List.partition (fn (v, e) => (case e of XVar w => eq_var (v, w) | _ => false)) (params ~~ es);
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
  in s @ now @ later @ (if ! (#frame st) then [Set ("vm.sp", T "sf")] else []) @ [Continue] end;


(* functions *)

fun rep_text RV = "V" | rep_text RB = "bool" | rep_text RU = "()";

fun effects ({fails, os, ...}: Analysis.props) = (if os then " needs { Os }" else "") ^ (if fails then " fails { Ex }" else "");

fun generics c = (case code_owner c of NONE => "" | SOME f => "<K: " ^ fctor_name f ^ ".ARG>");

fun new_state c looping : st =
 {code = c, names = Unsynchronized.ref Inttab.empty, used = Unsynchronized.ref Symtab.empty, frame = Unsynchronized.ref false,
  depth = Unsynchronized.ref 0, polls = Unsynchronized.ref false, looping = looping,
  group = (case Inttab.lookup (! Analysis.groups) (code_id c) of SOME (g, _) => g | NONE => ~1), handlers = Unsynchronized.ref 0};

(*Small functions that only call others like them.*)
fun is_tiny c =
  let
    exception No;
    fun cyclic c = (case Inttab.lookup (! Analysis.groups) (code_id c) of SOME (_, b) => b | NONE => true);
    fun check c = if cyclic c orelse size_cx (code_body c) > 20 then raise No else go (code_body c) ()
    and go e () =
      (case e of
        XCall (d, _, es) => (check d; fold go es ())
      | XApp _ => raise No | XArg _ => raise No | XHandle _ => raise No | XWhile _ => raise No | XRaise _ => raise No
      | XMatch _ => raise No
      | _ => fold_cx go e ());
  in is_none (code_owner c) andalso (check c; true) handle No => false end;

(*The lines of a function.*)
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
    val props = Analysis.code_props c;
    val roots = filter is_root params';
    val poll =
      if ! (#polls st) andalso #alloc props then [Do (Call (arity "poll" (length roots), map (T o name_var st) roots @ [mvm], false), 0)]
      else [];
    val changed = if looping then changed_params c else [];
    val head =
      (if is_tiny c then "@inline(always) " else "") ^ "pub fn " ^ code_name c ^ generics c ^ "(" ^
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
  in head :: block_lines stmts' @ ["}"] end

and changed_params c =
  let
    val params = code_params c;
    fun go e acc =
      (case e of
        XCall (d, i, es) =>
          if code_id d = code_id c andalso is_own i then
            fold (fn (v, e) => (case e of XVar w => if eq_var (v, w) then I else insert eq_var v | _ => insert eq_var v)) (params ~~ es) acc
          else acc
      | XLet (_, _, b, _) => go b acc
      | XSeq (_, b, _) => go b acc
      | XIf (_, b, c, _) => acc |> go b |> go c
      | XMatch (_, cs, _, _) => fold (go o #body) cs acc
      | _ => acc);
    val vs = go (code_body c) [];
  in filter (fn v => exists (fn w => eq_var (v, w)) vs) params end

and block_lines b = Blood.block 4 b;

end;
