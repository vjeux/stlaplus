(*  Title:      lift.ML

Functions inside of functions become functions of their own: what they use of the outer ones is passed as additional
parameters. A function that is used as a value becomes a closure.
*)

structure Lift =
struct

open Core;

(* codes of the functions at the top level *)

val codes = Unsynchronized.ref (Inttab.empty: code Inttab.table);

fun code_of_top (t as Top {id, name, owner, ty, loc, ...}) =
  (case Inttab.lookup (! codes) id of
    SOME c => c
  | NONE =>
      (case top_def t of
        Function {pars, ret, ...} =>
          let
            val c = Code {id = id, name = name, owner = owner, env = [], pars = pars, ret = ret,
              body = Unsynchronized.ref XUnit, ty = ty, loc = loc};
            val _ = Unsynchronized.change codes (Inttab.update (id, c));
          in c end
      | _ => raise Error ("not a function: " ^ name, loc)));


(* free variables, in the order of their first use *)

fun insert_var v vs = if exists (fn w => eq_var (v, w)) vs then vs else vs @ [v];

fun free_vars e =
  let
    fun add bound v (seen, vs) =
      if Inttab.defined bound (#id v) orelse Inttab.defined seen (#id v) then (seen, vs)
      else (Inttab.update (#id v, ()) seen, v :: vs);
    fun bind vs bound = fold (fn v: var => Inttab.update (#id v, ())) vs bound;
    fun go bound e acc =
      (case e of
        XVar v => add bound v acc
      | XLam {pars, body, ...} => go (bind (pars_vars pars) bound) body acc
      | XLet (v, a, b, _) => acc |> go bound a |> go (bind [v] bound) b
      | XFix (fs, b, _) =>
          let val bound' = bind (map #1 fs) bound
          in acc |> fold (fn (_, {pars, body, ...}) => go (bind (pars_vars pars) bound') body) fs |> go bound' b end
      | XMatch (es, cs, _, _) =>
          acc |> fold (go bound) es |> fold (fn {pats, body, ...} =>
            let val bound' = bind (maps pat_vars pats) bound
            in fold (fold_pat_cx (go bound')) pats #> go bound' body end) cs
      | XHandle (a, v, b) => acc |> go bound a |> go (bind [v] bound) b
      | _ => fold_cx (go bound) e acc);
  in rev (#2 (go Inttab.empty e (Inttab.empty, []))) end;

fun lam_free ({pars, body, ...}: lam) =
  let val ps = pars_vars pars
  in filter_out (fn v => exists (fn w => eq_var (v, w)) ps) (free_vars body) end;


(* lifting *)

type local_fun = {code: code, env: var list};

val new_codes = Unsynchronized.ref ([]: code list);

fun own owner = Option.map (K IK) owner;

(*A name for an argument that has to be evaluated before.*)
fun temp () = new_var "t" RV false;

fun bind_args (pars: par list) args k =
  (*passes the flat arguments to k*)
  let
    val n = length pars;
    fun direct (P1 _, _) = true
      | direct (PN vs, XTuple es) = length es = length vs
      | direct (PN vs, e) = (case e of XVar _ => true | XUnit => true | _ => null vs andalso Simp.simple e);
    val pairs = pars ~~ args;
    val last = fold (fn (i, p) => fn l => if direct p then l else i) (map_index I pairs) ~1;
    fun flat (P1 _, e) = [e]
      | flat (PN vs, XTuple es) = es
      | flat (PN [], e) = (drop_value "an argument that the function does not use" e; [])
      | flat (PN vs, e) = map (fn i => XSel (i, e)) (0 upto length vs - 1);
    fun go i [] acc = k (maps flat (rev acc))
      | go i ((p, e) :: rest) acc =
          if i > last orelse Simp.simple e then go (i + 1) rest ((p, e) :: acc)
          else
            (case (p, e) of
              (PN [], _) => XSeq (e, go (i + 1) rest ((p, XUnit) :: acc), 0)
            | (PN vs, XTuple es) =>
                if length es = length vs then
                  let
                    val ts = map (fn e => if Simp.simple e then (NONE, e) else let val t = temp () in (SOME t, e) end) es;
                    val es' = map (fn (NONE, e) => e | (SOME t, _) => XVar t) ts;
                  in fold_rev (fn (SOME t, e) => (fn b => XLet (t, e, b, 0)) | _ => I) ts (go (i + 1) rest ((p, XTuple es') :: acc)) end
                else let val t = temp () in XLet (t, e, go (i + 1) rest ((p, XVar t) :: acc), 0) end
            | _ => let val t = temp () in XLet (t, e, go (i + 1) rest ((p, XVar t) :: acc), 0) end);
  in go 0 pairs [] end;

fun saturate code inst env args =
  let
    val pars = code_pars code;
    val n = length pars;
    val env' = map XVar env;
    val _ = goes_arguments (Int.min (n, length args));
  in
    if length args >= n then
      let
        val (args1, args2) = chop n args;
        fun over e = if null args2 then e else XApp (e, args2);
      in
        (case bind_args pars args1 (fn es => XCall (code, inst, env' @ es)) of
          e => over e)
      end
    else if null args then XFun (code, inst, 0, env')
    else bind_args (take (length args) pars) args (fn es => XFun (code, inst, length args, env' @ es))
  end;

fun the_lam (XLam lam) = lam | the_lam _ = raise Fail "the_lam";

(*Functions for primitives and constructors that are used as values.*)
val shared = Unsynchronized.ref (Symtab.empty: code Symtab.table);

fun shared_code key make =
  (case Symtab.lookup (! shared) key of
    SOME c => c
  | NONE => let val c = make () in Unsynchronized.change shared (Symtab.update (key, c)); c end);

fun prim_code n ty =
  shared_code ("prim " ^ n ^ " " ^ Elab.prim_desc n ty) (fn () =>
    let
      val r = (case ty of Dump.TFun (_, r) => r | _ => raise Fail "prim_code");
      val size = Elab.prim_size n ty;
      val vs = map (fn i => new_var ("x" ^ string_of_int i) RV false) (1 upto size);
      val pars = if size = 1 then [P1 (hd vs)] else [PN vs];
      val id = new_id ();
      val _ = Unsynchronized.change made_for (Inttab.update (id, number_of n));
      val name = String.translate (fn #"." => "_" | c => if Char.isAlphaNum c orelse c = #"_" then String.str c else "_" ^ Elab.symbol c) n;
    in
      Code {id = id, name = Elab.unique ("Prim." ^ name), owner = NONE, env = [], pars = pars, ret = rep_of r,
        body = Unsynchronized.ref (XPrim (n, ty, map XVar vs)), ty = ty, loc = no_loc}
    end);

fun con_code (con as {name, flat, ...}: con) =
  shared_code ("con " ^ name) (fn () =>
    let
      val vs = map (fn i => new_var ("x" ^ string_of_int i) RV false) (1 upto flat);
      val pars = if flat = 1 then [P1 (hd vs)] else [PN vs];
    in
      Code {id = new_id (), name = Elab.unique (name ^ "_con"), owner = NONE, env = [], pars = pars, ret = RV,
        body = Unsynchronized.ref (XCon (con, map XVar vs)), ty = Dump.TBad, loc = no_loc}
    end);

fun lift_code owner prefix (fenv: local_fun Inttab.table) =
  let
    fun lookup (v: var) = Inttab.lookup fenv (#id v);

    fun new_code (lam as {pars, ret, name, loc, ...}: lam) env =
      let
        val c = Code {id = new_id (), name = Elab.unique (prefix ^ "_" ^ name), owner = owner, env = env, pars = pars, ret = ret,
          body = Unsynchronized.ref XUnit, ty = Dump.TBad, loc = loc};
        val _ = new_codes := c :: ! new_codes;
      in c end;

    (*what a function needs from outside: variables of the functions that it uses belong to it*)
    fun needs (lam: lam) =
      let
        fun one v vs = (case lookup v of SOME {env, ...} => fold insert_var env vs | NONE => if #rep v = RU then vs else insert_var v vs);
      in fold one (lam_free lam) [] end;

    fun lift e =
      (case e of
        XVar v => (case lookup v of SOME {code, env} => XFun (code, own owner, 0, map XVar env) | NONE => e)
      | XTop (t, i) => (case top_def t of Function _ => XFun (code_of_top t, i, 0, []) | _ => e)
      | XApp (f, args) =>
          let val args' = map lift args in
            (case f of
              XVar v =>
                (case lookup v of
                  SOME {code, env} => saturate code (own owner) env args'
                | NONE => XApp (f, args'))
            | XTop (t, i) =>
                (case top_def t of
                  Function _ => saturate (code_of_top t) i [] args'
                | _ => XApp (f, args'))
            | XParam (p as Param {ty, exn = false, ...}) =>
                let val (tys, _) = strip_fun ty in
                  if null tys orelse length args < length tys then XApp (f, args')
                  else
                    let
                      fun par ty = if is_unit ty then PN [] else if ty_size ty = 1 then P1 (temp ()) else PN (replicate (ty_size ty) (temp ()));
                      val (args1, args2) = chop (length tys) args';
                      val _ = goes_arguments (length tys);
                      val e = bind_args (map par tys) args1 (fn es => XArg (p, es));
                    in if null args2 then e else XApp (e, args2) end
                end
            | _ => XApp (lift f, args'))
          end
      | XPrimRef (n, ty as Dump.TFun _) => XFun (prim_code n ty, NONE, 0, [])
      | XPrimRef (n, ty) => XPrim (n, ty, [])
      | XLam {pars, body = XCon (con, xs), name = "con", ...} =>
          if forall (fn XVar _ => true | _ => false) xs then XFun (con_code con, NONE, 0, []) else lift_lam (the_lam e)
      | XLam lam => lift_lam lam
      | XLet (v, XLam lam, b, _) =>
          let
            val env = needs lam;
            val code = new_code {pars = #pars lam, body = XUnit, ret = #ret lam, name = #name v, loc = #loc lam} env;
            val Code {body, ...} = code;
            val _ = body := lift (#body lam);
          in lift_code owner prefix (Inttab.update (#id v, {code = code, env = env}) fenv) b end
      | XFix (fs, b, _) =>
          let
            val names = map #1 fs;
            fun mate v = exists (fn w => eq_var (v, w)) names;
            val direct = map (fn (_, lam) => List.partition mate (needs lam)) fs;
            (*functions of a group need what the others need that they call*)
            fun close envs =
              let
                val envs' = map2 (fn (mates, _) => fn env =>
                  fold (fn m => fold insert_var (nth envs (find_index (fn w => eq_var (m, w)) names))) mates env) direct envs;
              in if map length envs' = map length envs then envs else close envs' end;
            val envs = close (map #2 direct);
            val cs = map2 (fn (v, lam) => fn env =>
              new_code {pars = #pars lam, body = XUnit, ret = #ret lam, name = #name v, loc = #loc lam} env) fs envs;
            val fenv' = fold (fn ((v, _), (c, env)) => Inttab.update (#id v, {code = c, env = env})) (fs ~~ (cs ~~ envs)) fenv;
            val _ = List.app (fn ((_, lam), Code {body, ...}) => body := lift_code owner prefix fenv' (#body lam)) (fs ~~ cs);
          in lift_code owner prefix fenv' b end
      | _ => map_cx lift e)
    and lift_lam lam =
      let
        val env = needs lam;
        val code = new_code lam env;
        val Code {body, ...} = code;
        val _ = body := lift (#body lam);
      in XFun (code, own owner, 0, map XVar env) end;
  in lift end;


(* patterns: variables that stand for a whole value, and values that are taken apart *)

fun subst_vars tab =
  let
    fun go e = (case e of XVar v => (case Inttab.lookup tab (#id v) of SOME x => x | NONE => e) | _ => map_cx go e);
  in if Inttab.is_empty tab then I else go end;

(*Arguments of constructors that are used as one value: a tuple that is made for them.*)
fun split_whole p =
  (case p of
    PAs (v, p) => let val (p', bs) = split_whole p in (PAs (v, p'), bs) end
  | PCon (c, ps, whole) =>
      let val (ps', bs) = split_list (map split_whole ps)
      in (PCon (c, ps', NONE), (case whole of SOME v => [(v, XTuple (map Simp.field_var ps))] | NONE => []) @ flat bs) end
  | PTuple ps => let val (ps', bs) = split_list (map split_whole ps) in (PTuple ps', flat bs) end
  | PExn (e, n, SOME p) => let val (p', bs) = split_whole p in (PExn (e, n, SOME p'), bs) end
  | PRef p => let val (p', bs) = split_whole p in (PRef p', bs) end
  | _ => (p, []));

fun norm e =
  (case e of
    XMatch (es, cs, k, l) =>
      let
        val es' = map norm es;
        (*all values that are taken apart have names*)
        val used = map_index (fn (i, _) => exists (fn {pats, ...}: clause => (case nth pats i of PWild => false | _ => true)) cs) es;
        val named = map2 (fn e => fn u =>
          (case e of
            XVar _ => (NONE, e)
          | _ => if Simp.atom e then (NONE, e) else let val t = temp () in (SOME (t, e), XVar t) end)) es' used;
        val atoms = map #2 named;
        fun clause {pats, body, line} =
          let
            val (pats, wholes) = split_list (map split_whole pats);
            val body = fold_rev (fn (v, e) => fn b => if Simp.occurs v b then XLet (v, e, b, 0) else b) (flat wholes) body;
            fun column (p, x) tab =
              (case p of
                PVar v => (PWild, Inttab.update (#id v, x) tab)
              | PAs (v, p) => column (p, x) (Inttab.update (#id v, x) tab)
              | _ => (p, tab));
            val (pats', tab) = fold_map column (pats ~~ atoms) Inttab.empty;
          in {pats = map (map_pat_cx norm) pats', body = norm (subst_vars tab body), line = line} end;
      in fold_rev (fn (SOME (t, e), _) => (fn b => XLet (t, e, b, 0)) | _ => I) named (XMatch (atoms, map clause cs, k, l)) end
  | _ => map_cx norm e);

(*later arguments are only evaluated before the first one is applied if that makes no difference*)
fun split_apps e =
  (case map_cx split_apps e of
    XApp (f, args) =>
      let
        fun go f [] = f
          | go f (a :: rest) =
              let val (now, later) = chop_prefix Simp.simple rest
              in go (XApp (f, a :: now)) later end;
      in go f args end
  | e' => e');


(* functions that only answer another function *)

(*f x y where the body of f is a closure: the function of the closure is called at once.*)
fun short_cut e =
  (case map_cx short_cut e of
    e' as XApp (XCall (c, i, es), args) =>
      (case code_body c of
        XFun (d, j, k, vals) =>
          if forall Simp.atom vals then
            let
              val params = code_params c;
              val names = map2 (fn v: var => fn e => if Simp.atom e then (NONE, e) else let val t = new_var "t" (#rep v) (#imm v) in (SOME t, XVar t) end) params es;
              val tab = fold2 (fn v: var => fn (_, x) => Inttab.update (#id v, x)) params names Inttab.empty;
              fun needed (v: var) = exists (fn XVar w => eq_var (v, w) | _ => false) vals;
              val _ = List.app (fn (v, e) => if Simp.atom e andalso not (needed v) then drop_value "an argument that the function does not use" e else ()) (params ~~ es);
              fun subst e = (case e of XVar v => the_default e (Inttab.lookup tab (#id v)) | _ => e);
              fun view e = (case i of NONE => e | SOME inst => view_cx inst e);
              val vals' = map (subst o view) vals;
              val j' = (case i of NONE => j | SOME inst => Option.map (view_inst (SOME inst)) j);
              val pars = drop k (code_pars d);
              val _ = (goes (XCall (c, i, [])); comes (XFun (d, j, k, vals)); goes_arguments (Int.min (length args, length pars)));
              val b =
                if length args >= length pars then
                  let val (args1, args2) = chop (length pars) args
                  in
                    bind_args pars args1 (fn es => XCall (d, j', vals' @ es))
                    |> (fn e => if null args2 then e else short_cut (XApp (e, args2)))
                  end
                else bind_args (take (length args) pars) args (fn es => XFun (d, j', k + length args, vals' @ es));
            in fold_rev (fn ((SOME t, _), e) => (fn b => XLet (t, e, b, 0)) | _ => I) (names ~~ es) b end
          else e'
      | _ => e')
  | e' => e');


fun short_cuts codes = codes |> List.app (fn c as Code {body, ...} =>
  let val e = ! body in body := audit "shortening calls" (K (code_name c)) [e] (fn () => short_cut e) single end);


(* whole programs *)

fun lift_eval owner prefix e =
  let
    fun run () =
      let
        val _ = new_codes := [];
        val e' = split_apps (norm (lift_code owner prefix Inttab.empty e));
        val inner = rev (! new_codes);
        val _ = List.app (fn Code {body = b, ...} => b := split_apps (norm (! b))) inner;
      in (e', inner) end;
  in audit "taking functions out of functions" (K prefix) [e] run (fn (e', inner) => e' :: map code_body inner) end;

fun lift_top t =
  (case top_def t of
    Function {body, name, ...} =>
      let
        val c as Code {body = b, name = cname, owner, ...} = code_of_top t;
        val (e', inner) = lift_eval owner cname body;
        val _ = b := e';
      in (c, inner) end
  | _ => raise Fail "lift_top");

end;
