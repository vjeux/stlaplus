(*  Title:      simp.ML

Applies known functions of functions (x |> f, f #> g, ...) while the order of evaluation stays the same, and removes
the names that this leaves behind.
*)

structure Simp =
struct

open Core;

(*Names of parameters of functions that were expanded.*)
val temp = "t";
fun is_temp (v: var) = #name v = temp;

fun atom e =
  (case e of
    XVar _ => true | XTop _ => true | XParam _ => true | XInt _ => true | XChr _ => true | XWord _ => true
  | XBool _ => true | XUnit => true | XStr _ => true | XCon0 _ => true | XPrimRef _ => true | _ => false);

val simple = Elab.simple;


(* occurrences *)

(*How often a variable occurs. In a function inside of the one that binds it an occurrence counts twice, since it may be
  needed often. Every variable that is bound has an entry.*)
fun count_occs e =
  let
    fun count level e (tab, levels) =
      (case e of
        XVar v =>
          let val inside = (case Inttab.lookup levels (#id v) of SOME l => level > l | NONE => level > 0)
          in (Inttab.map_default (#id v, 0) (fn n => n + (if inside then 2 else 1)) tab, levels) end
      | XLam {body, ...} => count (level + 1) body (tab, levels)
      | XFix (fs, b, _) => (tab, levels) |> fold (fn (_, {body, ...}) => count (level + 1) body) fs |> count level b
      | XLet (v, a, b, _) =>
          (Inttab.default (#id v, 0) tab, Inttab.update (#id v, level) levels) |> count level a |> count level b
      | _ => fold_cx (count level) e (tab, levels));
  in #1 (count 0 e (Inttab.empty, Inttab.empty)) end;

fun occurs v e =
  let
    exception Yes;
    fun go e () = (case e of XVar w => if eq_var (v, w) then raise Yes else () | _ => fold_cx go e ());
  in (go e (); false) handle Yes => true end;

datatype first = Found | Clean | Blocked;

(*Local functions, with the number of their arguments.*)
val local_funs = Unsynchronized.ref (Inttab.empty: int Inttab.table);

(*So many arguments are evaluated before the function runs. If it answers another function, that one gets the rest, and those
  arguments are evaluated after the first call. Of an unknown function only the first argument is safe.*)
fun arity f =
  (case f of
    XTop (t, _) => (case top_def t of Function {pars, ...} => length pars | _ => 1)
  | XVar v => the_default 1 (Inttab.lookup (! local_funs) (#id v))
  | XLam {pars, ...} => length pars
  | _ => 1);

(*Whether the evaluation of an expression comes to v before anything else happens.*)
fun first v e =
  let
    fun list [] = Clean
      | list (e :: es) = (case first v e of Clean => list es | r => r);
    fun after es r = (case list es of Clean => r | r => r);
  in
    (case e of
      XVar w => if eq_var (v, w) then Found else Clean
    | XCon (_, es) => list es
    | XTuple es => list es
    | XList es => list es
    | XSel (_, e) => first v e
    | XExn (i, _, e) => list [i, e]
    | XLam _ => if occurs v e then Blocked else Clean
    | XFix (fs, b, _) => if exists (fn (_, {body, ...}) => occurs v body) fs then Blocked else first v b
    | XApp (f, es) => after (f :: take (Int.max (1, arity f)) es) Blocked
    | XPrim (_, _, es) => after es Blocked
    | XLet (_, a, b, _) => (case first v a of Clean => if simple a then first v b else Blocked | r => r)
    | XSeq (a, b, _) => (case first v a of Clean => if simple a then first v b else Blocked | r => r)
    | XIf (a, _, _, _) => after [a] Blocked
    | XMatch (es, _, _, _) => after es Blocked
    | XRaise (e, _) => after [e] Blocked
    | XSet (_, _, e) => after [e] Blocked
    | XHandle _ => Blocked
    | XWhile _ => Blocked
    | _ => if atom e orelse simple e then Clean else Blocked)
  end;


(* functions that are expanded where they are used *)

val inlines = Unsynchronized.ref (Inttab.empty: lam Inttab.table);

(*Whether a parameter is applied, so that expanding can save a closure.*)
fun applies_param ({pars, body, ...}: lam) =
  let
    val vs = pars_vars pars;
    fun mem v = exists (fn w => eq_var (v, w)) vs;
    exception Yes;
    fun go e () =
      (case e of
        XApp (XVar v, _) => if mem v then raise Yes else fold_cx go e ()
      | _ => fold_cx go e ());
  in (go body (); false) handle Yes => true end;

fun has_loop cases e =
  let
    exception Yes;
    fun go e () =
      (case e of
        XFix _ => raise Yes | XWhile _ => raise Yes | XHandle _ => raise Yes | XRaise _ => raise Yes | XExnId _ => raise Yes
      | XMatch (_, cs, _, _) => if not cases andalso length cs > 1 then raise Yes else fold_cx go e ()
      | XTop (t, _) => (case top_def t of Undefined => raise Yes | _ => ())
      | _ => fold_cx go e ());
  in (go e (); false) handle Yes => true end;

fun may_inline (lam as {body, ...}: lam) =
  let val n = size_cx body in
    (n <= 5 orelse n <= 16 andalso applies_param lam) andalso not (has_loop false body) orelse
    n <= 24 andalso applies_param lam andalso not (has_loop true body)
  end;

(*Functions with a handler around the call of a parameter are expanded if that is a known function (Same.commit).*)
val handlers = Unsynchronized.ref (Inttab.empty: lam Inttab.table);

fun may_handle (lam as {body, ...}: lam) =
  let
    exception No;
    fun go e () =
      (case e of
        XFix _ => raise No | XWhile _ => raise No | XRaise _ => raise No | XExnId _ => raise No | XLam _ => raise No
      | XTop (t, _) => (case top_def t of Undefined => raise No | _ => ())
      | _ => fold_cx go e ());
  in (case body of XHandle _ => size_cx body <= 16 andalso applies_param lam andalso (go body (); true) | _ => false) handle No => false end;

fun note_inline top lam =
  if may_inline lam then Unsynchronized.change inlines (Inttab.update (top_id top, lam))
  else if may_handle lam then Unsynchronized.change handlers (Inttab.update (top_id top, lam))
  else ();

fun temp_lam ({pars, body, ret, name, loc}: lam) : lam =
  let
    (*all variables of the function become temporary ones*)
    fun var (v: var) : var = {id = #id v, name = temp, rep = #rep v, imm = #imm v};
    fun par (P1 v) = P1 (var v) | par (PN vs) = PN (map var vs);
    fun pat p =
      (case p of
        PVar v => PVar (var v)
      | PAs (v, p) => PAs (var v, pat p)
      | PCon (c, ps, v) => PCon (c, map pat ps, Option.map var v)
      | PTuple ps => PTuple (map pat ps)
      | PExn (e, n, p) => PExn (cx e, n, Option.map pat p)
      | PRef p => PRef (pat p)
      | p => p)
    and cx e =
      (case e of
        XVar v => XVar (var v)
      | XLam {pars, body, ret, name, loc} => XLam {pars = map par pars, body = cx body, ret = ret, name = name, loc = loc}
      | XLet (v, a, b, l) => XLet (var v, cx a, cx b, l)
      | XMatch (es, cs, k, l) =>
          XMatch (map cx es, map (fn {pats, body, line} => {pats = map pat pats, body = cx body, line = line}) cs, k, l)
      | _ => map_cx cx e);
  in rename_lam Inttab.empty {pars = map par pars, body = cx body, ret = ret, name = name, loc = loc} end;


(* values that nobody needs *)

(*A simple expression has no effect, and a function in it is never called.*)
fun unused e b = (drop_value "in a value that nothing uses" e; b);
(*env: what the variables in it were going to be replaced by*)
fun not_taken env e b =
  let fun go e = (case e of XVar v => (case Inttab.lookup env (#id v) of SOME e' => e' | NONE => e) | _ => map_cx go e)
  in (drop_part "behind a test with a known answer" (go e); b) end;


(* application *)

fun primitive n ty args =
  (*the first argument is taken apart*)
  (case args of
    [] => XPrimRef (n, ty)
  | a :: rest =>
      let
        val size = Elab.prim_size n ty;
        val _ = goes_arguments 1;
        (*the function for the slow case is not needed*)
        fun trim [a, b, c as XPrimRef _] = (goes c; [a, b, XUnit])
          | trim es = es;
        fun call es = (case rest of [] => XPrim (n, ty, trim es) | _ => XApp (XPrim (n, ty, trim es), rest));
      in
        if size = 1 then call [a]
        else
          (case a of
            XTuple es => call es
          | XUnit => call []
          | _ =>
              if size = 0 then XSeq (a, call [], 0)
              else
                let val v = new_var temp RV false
                in XLet (v, a, call (map (fn i => XSel (i, XVar v)) (0 upto size - 1)), 0) end)
      end);

fun apply f args =
  (case f of
    XApp (g, bs) => apply g (bs @ args)
  | XLam lam => beta lam args
  | XLet (v, a, b, l) => XLet (v, a, apply b args, l)
  | XSeq (a, b, l) => XSeq (a, apply b args, l)
  | XPrimRef (n, ty) => primitive n ty args
  | XTop (t, i) =>
      (case Inttab.lookup (! inlines) (top_id t) of
        SOME lam =>
          let
            val lam' = (case i of NONE => lam | SOME inst => map_lam (view_cx inst) lam);
            val _ = (goes f; comes (#body lam'));
          in beta (temp_lam lam') args end
      | NONE => XApp (f, args))
  | _ => XApp (f, args))

and beta ({pars, body, ret, name, loc}: lam) args =
  (case (pars, args) of
    ([], []) => body
  | ([], _) => apply body args
  | (_, []) => XLam {pars = pars, body = body, ret = ret, name = name, loc = loc}
  | (P1 v :: ps, a :: rest) => (goes_arguments 1; XLet (v, a, beta {pars = ps, body = body, ret = ret, name = name, loc = loc} rest, 0))
  | (PN vs :: ps, a :: rest) =>
      let
        val _ = goes_arguments 1;
        fun b () = beta {pars = ps, body = body, ret = ret, name = name, loc = loc} rest;
      in
        (case a of
          XTuple es =>
            if length es = length vs then fold_rev (fn (v, e) => fn b => XLet (v, e, b, 0)) (vs ~~ es) (b ())
            else raise Error ("number of arguments of " ^ name, loc)
        | _ =>
            if null vs then (if simple a then unused a (b ()) else XSeq (a, b (), 0))
            else
              let val t = new_var temp RV false
              in XLet (t, a, fold_rev (fn (i, v) => fn b => XLet (v, XSel (i, XVar t), b, 0)) (map_index I vs) (b ()), 0) end)
      end);


(* patterns that always match *)

fun bind_pat p e b line =
  (case p of
    PWild => if simple e then unused e b else XSeq (e, b, line)
  | PVar v => XLet (v, e, b, line)
  | PAs (v, p) => XLet (v, e, bind_pat p (XVar v) b line, line)
  | PTuple ps => bind_fields ps e b line
  | PCon (_, ps, NONE) => bind_fields ps e b line
  | PCon (_, ps, SOME v) =>
      (*the argument of the constructor as a tuple*)
      bind_fields ps e (XLet (v, XTuple (map field_var ps), b, line)) line
  | PRef p => bind_pat p (XPrim ("ref.get", Dump.TBad, [e])) b line
  | _ => raise Fail "bind_pat")

and field_var p =
  (case p of PVar v => XVar v | PAs (v, _) => XVar v | _ => raise Fail "field_var")

and bind_fields ps e b line =
  if forall (fn PWild => true | _ => false) ps then (if simple e then unused e b else XSeq (e, b, line))
  else
    (case e of
      XVar _ => fold_rev (fn (i, p) => fn b => bind_pat p (XSel (i, e)) b line) (map_index I ps) b
    | _ =>
        let val t = new_var temp RV false
        in XLet (t, e, bind_fields ps (XVar t) b line, line) end);


(* tuples that are only taken apart *)

(*Whether every use of v, a tuple of n fields, takes a field or passes it to something that does so. A clause can give it another name.*)
fun only_fields v n e =
  let
    exception No;
    fun is_v e = (case e of XVar w => eq_var (v, w) | _ => false);
    fun is_tuple p body = (case p of PTuple ps => length ps = n | PWild => true | PVar w => only_fields w n body | _ => false);
    fun go e () =
      (case e of
        XVar w => if eq_var (v, w) then raise No else ()
      | XSel (_, XVar _) => ()
      | XApp (XTop (t, _), args) =>
          let
            val pars = (case top_def t of Function {pars, ...} => pars | _ => []);
            fun arg i e =
              if is_v e andalso i < length pars then (case nth pars i of PN vs => if length vs = n then () else raise No | _ => raise No)
              else go e ();
          in List.app (fn (i, e) => arg i e) (map_index I args) end
      | XMatch (es, cs, k, _) =>
          (List.app (fn (i, e) =>
              if is_v e andalso k <> Reraise andalso forall (fn {pats, body, ...} => is_tuple (nth pats i) body) cs then () else go e ()) (map_index I es);
            List.app (fn {pats, body, ...} => (List.app (fn p => fold_pat_cx go p ()) pats; go body ())) cs)
      | _ => fold_cx go e ());
  in (go e (); true) handle No => false end;


(* one round *)

fun split_columns es (clauses: clause list) =
  let
    (*a name for a whole tuple, which is not needed as such*)
    fun is_tuple_or_name n (p, {body, ...}: clause) =
      (case p of PTuple _ => true | PWild => true | PVar w => only_fields w n body | _ => false);
    fun name_column (i, e) clauses =
      (case e of
        XTuple fs =>
          if forall atom fs andalso exists (fn {pats, ...}: clause => (case nth pats i of PTuple _ => true | _ => false)) clauses andalso
            exists (fn {pats, ...}: clause => (case nth pats i of PVar _ => true | _ => false)) clauses andalso
            forall (fn c as {pats, ...}: clause => is_tuple_or_name (length fs) (nth pats i, c)) clauses
          then
            clauses |> map (fn c as {pats, body, line} =>
              (case nth pats i of
                PVar w => {pats = nth_map i (K PWild) pats, body = XLet (w, XTuple fs, body, 0), line = line}
              | _ => c))
          else clauses
      | _ => clauses);
    val clauses = fold name_column (map_index I es) clauses;
    val cols = map_index (fn (i, e) => (e, map (fn {pats, ...}: clause => nth pats i) clauses)) es;
    fun is_tuple pats = forall (fn PTuple _ => true | PWild => true | _ => false) pats;
    fun split (e, pats) =
      (case e of
        XTuple es =>
          if is_tuple pats then
            let val sub = map (Elab.split_pat (length es)) pats
            in maps split (map_index (fn (j, e) => (e, map (fn ps => nth ps j) sub)) es) end
          else [(e, pats)]
      | _ => [(e, pats)]);
    val cols' = maps split cols;
  in
    (map #1 cols', map_index (fn (i, {body, line, ...}: clause) =>
      {pats = map (fn (_, pats) => nth pats i) cols', body = body, line = line}) clauses)
  end;

fun partial_app e =
  (*a known function with fewer arguments than it takes, all of them simple*)
  (case e of
    XApp (XTop (t, _), args) =>
      (case top_def t of
        Function {pars, ...} => length args < length pars andalso forall simple args
      | _ => false)
  | XApp (XVar v, args) =>
      (case Inttab.lookup (! local_funs) (#id v) of
        SOME n => length args < n andalso forall simple args
      | NONE => false)
  | _ => false);

fun known_fun e =
  (case e of
    XLam _ => true
  | XVar v => Inttab.defined (! local_funs) (#id v)
  | XTop (t, _) => (case top_def t of Function _ => true | _ => false)
  | _ => partial_app e);

(*Whether the parameters that lam applies get known functions.*)
fun has_known ({pars, body, ...}: lam) args =
  let
    fun applied v e = (case e of XApp (XVar w, _) => eq_var (v, w) orelse fold_cx (fn e => fn b => b orelse applied v e) e false
      | _ => fold_cx (fn e => fn b => b orelse applied v e) e false);
  in
    length args >= length pars andalso
    forall (fn (P1 v, a) => not (applied v body) orelse known_fun a | (PN vs, _) => not (exists (fn v => applied v body) vs)) (pars ~~ take (length pars) args)
  end;

fun one_round e =
  let
    val occs = count_occs e;
    (*new variables of this round are looked at in the next one*)
    fun occ (v: var) = the_default 1000 (Inttab.lookup occs (#id v));
    val changed = Unsynchronized.ref false;
    fun change x = (changed := true; x);

    fun var env (v: var) = (case Inttab.lookup env (#id v) of SOME e => e | NONE => XVar v);
    fun pat env p = map_pat_cx (cx env) p
    and lam env ({pars, body, ret, name, loc}: lam) : lam =
      (*functions of functions become one*)
      (case cx env body of
        XLam {pars = pars', body = body', ret = ret', ...} =>
          change {pars = pars @ pars', body = body', ret = ret', name = name, loc = loc}
      | body' as XApp (XTop (t, _), args) =>
          (*a known function that waits for more arguments*)
          (case top_def t of
            Function {pars = pars1, ret = ret1, ...} =>
              if length args < length pars1 andalso forall simple args then
                let
                  val {pars = pars', ...} =
                    rename_lam Inttab.empty {pars = drop (length args) pars1, body = XUnit, ret = ret1, name = "", loc = loc};
                  fun arg (P1 v) = XVar v | arg (PN []) = XUnit | arg (PN vs) = XTuple (map XVar vs);
                in change {pars = pars @ pars', body = XApp (body', map arg pars'), ret = ret1, name = name, loc = loc} end
              else {pars = pars, body = body', ret = ret, name = name, loc = loc}
          | _ => {pars = pars, body = body', ret = ret, name = name, loc = loc})
      | body' => {pars = pars, body = body', ret = ret, name = name, loc = loc})
    and cx env e =
      (case e of
        XVar v => var env v
      | XApp (f, args) =>
          let
            val f' = cx env f;
            val args' = map (cx env) args;
          in
            (case f' of
              XVar _ => XApp (f', args')
            | XParam _ => XApp (f', args')
            | XTop (t, _) =>
                if Inttab.defined (! inlines) (top_id t) then change (apply f' args')
                else
                  (case Inttab.lookup (! handlers) (top_id t) of
                    SOME lam =>
                      if has_known lam args' then (goes f'; comes (#body lam); change (beta (temp_lam lam) args')) else XApp (f', args')
                  | NONE => XApp (f', args'))
            | XIf _ => XApp (f', args')
            | XMatch _ => XApp (f', args')
            | XSel _ => XApp (f', args')
            | XHandle _ => XApp (f', args')
            | XPrim _ => XApp (f', args')
            | XFix _ => XApp (f', args')
            | XRaise _ => XApp (f', args')
            | _ => change (apply f' args'))
          end
      | XLam l => XLam (lam env l)
      | XLet (v, a, b, l) =>
          let
            val a' = cx env a;
            val n = occ v;
            fun subst x =
             (if occurs v b then () else drop_value "in a value that nothing uses" x;  (*n can be too large by now*)
              change (cx (Inttab.update (#id v, x) env) b));
          in
            (case a' of
              XLet (w, c, d, l') => change (XLet (w, c, cx env (XLet (v, d, b, l)), l'))
            | _ =>
                if atom a' then subst a'
                else if (case a' of XTuple es => only_fields v (length es) b | _ => false) then
                  (case a' of
                    XTuple es =>
                      if forall atom es then subst a'
                      else
                        (*the fields are evaluated first*)
                        let val xs = map (fn e => if atom e then e else XVar (new_var temp RV false)) es in
                          change (fold_rev (fn (e, x) => fn b => (case x of XVar w => if atom e then b else XLet (w, e, b, 0) | _ => b)) (es ~~ xs)
                            (cx env (XLet (v, XTuple xs, b, l))))
                        end
                  | _ => raise Match)
                else if n = 0 andalso simple a' then unused a' (change (cx env b))
                else if n = 0 then change (XSeq (a', cx env b, l))
                else if (case a' of XLam _ => true | _ => false) andalso (n = 1 orelse is_temp v andalso n = 2 andalso once_lam v b) then subst a'
                else if partial_app a' andalso n = 1 then subst a'
                else if is_temp v andalso n = 1 andalso (case first v b of Found => true | _ => false) then subst a'
                else if is_temp v andalso n = 1 andalso simple a' then subst a'
                else XLet (v, a', cx env b, l))
          end
      | XFix (fs, b, l) =>
          let
            val _ = List.app (fn (v: var, {pars, ...}: lam) => Unsynchronized.change local_funs (Inttab.update (#id v, length pars))) fs;
            val b' = cx env b;
          in XFix (map (apsnd (lam env)) fs, b', l) end
      | XIf (a, b, c, l) =>
          (case cx env a of
            XBool true => not_taken env c (change (cx env b))
          | XBool false => not_taken env b (change (cx env c))
          | XLet (v, a1, a2, l') => change (XLet (v, a1, XIf (a2, cx env b, cx env c, l), l'))
          | a' => XIf (a', cx env b, cx env c, l))
      | XMatch (es, cs, k, l) =>
          let
            val es' = map (cx env) es;
            val cs' = map (fn {pats, body, line} => {pats = map (pat env) pats, body = cx env body, line = line}) cs;
            val (es'', cs'') = split_columns es' cs';
          in
            (case cs'' of
              [{pats, body, line}] =>
                if forall irrefutable pats then
                  (*all values are there before the first name is bound*)
                  (case (es'', pats) of
                    ([e], [p]) => change (bind_pat p e body line)
                  | _ =>
                      let
                        val vs = map (fn e => if atom e then e else XVar (new_var temp RV false)) es'';
                        val body' = fold_rev (fn (e, p) => fn b => bind_pat p e b line) (vs ~~ pats) body;
                      in
                        change (fold_rev (fn (e, x) => fn b =>
                          (case x of XVar v => if atom e then b else XLet (v, e, b, line) | _ => b)) (es'' ~~ vs) body')
                      end)
                else XMatch (es'', cs'', k, l)
            | _ => XMatch (es'', cs'', k, l))
          end
      | XSeq (a, b, l) =>
          let val a' = cx env a in
            if simple a' then unused a' (change (cx env b))
            else
              (case a' of
                XLet (w, c, d, l') => change (XLet (w, c, cx env (XSeq (d, b, l)), l'))
              | _ => XSeq (a', cx env b, l))
          end
      | XSel (i, e) =>
          (case cx env e of
            XTuple es => if forall simple es then unused (XTuple (nth_drop i es)) (change (nth es i)) else XSel (i, XTuple es)
          | XLet (v, a, b, l) => change (XLet (v, a, XSel (i, b), l))
          | e' => XSel (i, e'))
      | _ => map_cx (cx env) e)
    (*a function that is used once, inside of another one*)
    and once_lam v b =
      let
        fun count e n = (case e of XVar w => if eq_var (v, w) then n + 1 else n | _ => fold_cx count e n);
      in count b 0 = 1 end;
    val e' = cx Inttab.empty e;
  in (e', ! changed) end;

val where_ = Unsynchronized.ref "";
fun round e = audit "simplifying" (K (! where_)) [e] (fn () => one_round e) (single o #1);

fun rounds n e =
  if n = 0 then e
  else (case round e of (e', true) => rounds (n - 1) e' | (e', false) => e');

fun simplify e = rounds 12 e;

fun simplify_lam (lam: lam) : lam =
  (where_ := #name lam ^ " at " ^ #file (#loc lam) ^ ":" ^ string_of_int (#l1 (#loc lam));
  case simplify (XLam lam) of
    XLam lam' => lam'
  | _ => raise Fail "simplify_lam");
fun simplify_value e = (where_ := "a value"; simplify e);

(*Parameters that are tuples and only taken apart are passed as several values.*)
fun unpack tys (lam as {pars, body, ret, name, loc}: lam) : lam =
  let
    fun par (P1 v, Dump.TRec fs) =
          if length fs >= 2 andalso only_fields v (length fs) body then
            let val vs = map_index (fn (i, _) => new_var (#name v ^ string_of_int (i + 1)) RV false) fs in (PN vs, SOME (v, vs)) end
          else (P1 v, NONE)
      | par (p, _) = (p, NONE);
    val res = map par (take (length pars) (pars ~~ (take (length pars) (tys @ replicate (length pars) Dump.TBad))));
  in
    if forall (is_none o #2) res then lam
    else
      simplify_lam {pars = map #1 res, ret = ret, name = name, loc = loc,
        body = fold (fn (_, SOME (v, vs)) => (fn b => XLet (v, XTuple (map XVar vs), b, 0)) | _ => I) res body}
  end;

(*A known function with some of its arguments is a function, and nothing happens before it gets the others.*)
fun eta e =
  let
    fun value e =
      simple e orelse
      (case e of
        XApp (XTop (t, _), args) =>
          (case top_def t of Function {pars, ...} => length args < length pars andalso forall value args | _ => false)
      | XTuple es => forall value es
      | _ => false);
  in
    (case e of
      XApp (XTop (t, _), args) =>
        (case top_def t of
          Function {pars, ret, loc, ...} =>
            if value e then
              let
                val {pars = pars', ...} = rename_lam Inttab.empty {pars = drop (length args) pars, body = XUnit, ret = ret, name = "", loc = loc};
                fun arg (P1 v) = XVar v | arg (PN []) = XUnit | arg (PN vs) = XTuple (map XVar vs);
              in simplify (XLam {pars = pars', body = XApp (e, map arg pars'), ret = ret, name = top_name t, loc = loc}) end
            else e
        | _ => e)
    | _ => e)
  end;

val _ = Elab.eta := eta;
val _ = Elab.unpack := unpack;
val _ = Elab.simplify := simplify_value;
val _ = Elab.simplify_lam := simplify_lam;
val _ = Elab.note_function := note_inline;

end;
