(*  Title:      waits.ML

Folds over terms put functions together: fold f (t $ u) = fold f t #> fold f u. This builds a function for each part of the term and
calls them all afterwards. One can go through the term with the last argument at hand, too, if f does nothing yet when it gets only its
first arguments: then nobody can notice that it gets them later. "f waits for m more" says that: f with m arguments answers a function,
and does not do anything else.

Whether a function waits is known here, except that it can depend on functions that it got as arguments. So the program looks at these
functions, and takes the direct way only if they wait, too (waits1, waits2 in tables/calls.blood).

fold f t alone, without the last argument, does not go through the term then: it answers a function that does so when it gets this
argument. Such a function can be called several times, and what f does with its first arguments is done again each time. So f may only
do little there: the functions of the tables call nothing that calls itself.
*)

structure Waits =
struct

open Core;


(* what a function does *)

(*(i, m): the parameter number i, which is a function, waits for m more.*)
type conds = (int * int) list;

exception No;
val most = 3;   (*nobody asks for more arguments than this*)
fun merge (a: conds) (b: conds) = fold (insert (op =)) b a;

(*Primitives without any effect, which do not look at anything that can change either.*)
val calm_prims = Symtab.make_set
  ["eq.int", "neq.int", "eq.string", "neq.string", "eq.imm", "neq.imm", "eq.bool", "neq.bool", "eq", "neq", "not", "pointerEq", "isShort",
   "unsafeCast", "less", "lessEq", "greater", "greaterEq", "<", ">", "<=", ">="];
fun is_calm_prim (n, ty) =
  (Symtab.defined calm_prims n orelse Symtab.defined calm_prims (List.last (Elab.split_path n))) andalso not (#fails (Analysis.prim_info (n, ty)));

(*What is known of a variable: a parameter, or an expression that it stands for.*)
datatype source = Parameter of int | Value of cx;
type env = source Inttab.table;

(*For a function and a number m (their key): it does nothing when it is called, and its answer waits for m more. NONE if that is not so.
  little: it calls no functions that call themselves.*)
val little = Unsynchronized.ref false;
fun key c m = code_id c * 16 + m + (if ! little then 8 else 0);
fun is_little i = i mod 16 >= 8;
val _ = if most < 8 then () else raise Fail "waits: most";
val table = Unsynchronized.ref (Inttab.empty: conds option Inttab.table);
val asked = Unsynchronized.ref (Inttab.empty: (code * int) Inttab.table);
val work = Unsynchronized.ref ([]: int list);                              (*to be looked at*)
val users = Unsynchronized.ref (Inttab.empty: bool Inttab.table Inttab.table);    (*who asked for it, and whether for a function that it makes*)
val asking = Unsynchronized.ref ~1;                                        (*who asks, while the table is made*)

(*A new question. The table has the best answer at first, until something else is found: that is no answer before everything is settled.*)
fun ask c m =
  let val i = key c m in
    if Inttab.defined (! table) i then ()
    else
     (Unsynchronized.change asked (Inttab.update (i, (c, m))); Unsynchronized.change table (Inttab.update (i, SOME []));
      work := i :: ! work)
  end;

val settle_now = Unsynchronized.ref (fn () => ());
fun conditions_of made c m =
  let
    val i = key c m;
    val _ = ask c m;
    val _ =
      if ! asking < 0 then Unsynchronized.setmp little false (! settle_now) ()
      else Unsynchronized.change users (Inttab.map_default (i, Inttab.empty) (Inttab.map_default (! asking, made) (fn b => b orelse made)));
  in (case the (Inttab.lookup (! table) i) of SOME cs => cs | NONE => raise No) end;
val conditions = conditions_of false;

(*The evaluation of e does nothing.*)
fun calm (env: env) e : conds =
  (case e of
    XVar _ => [] | XTop _ => [] | XInt _ => [] | XChr _ => [] | XWord _ => [] | XLarge _ => [] | XReal _ => [] | XStr _ => []
  | XBool _ => [] | XUnit => [] | XCon0 _ => []
  | XCon ({name = "ref", ...}, _) => raise No
  | XCon (_, es) => calm_list env es
  | XTuple es => calm_list env es
  | XList es => calm_list env es
  | XSel (_, a) => calm env a
  | XExn (i, _, a) => calm_list env [i, a]
  | XFun (_, _, _, es) => calm_list env es
  | XLet (v, a, b, _) => merge (calm env a) (calm (Inttab.update (#id v, Value a) env) b)
  | XSeq (a, b, _) => calm_list env [a, b]
  | XIf (a, b, c, _) => calm_list env [a, b, c]
  | XMatch (es, cs, _, _) =>
      if exhaustive (map #pats cs) andalso not (exists (exists reads_ref o #pats) cs) then calm_list env (es @ map #body cs) else raise No
  | XPrim (n, ty, es) => if is_calm_prim (n, ty) then calm_list env es else raise No
  | XCall (c, _, es) => merge (calm_list env es) (passed env es (conditions c 0))
  | XApp (f, es) => merge (calm_list env (f :: es)) (waits env f (length es))
  | _ => raise No)
and calm_list env es = fold (fn e => fn cs => merge cs (calm env e)) es []

(*The value of e waits for m more.*)
and waits env e m : conds =
  if m > most then raise No else
  (case e of
    XVar v =>
      (case Inttab.lookup env (#id v) of
        SOME (Parameter i) => [(i, m)]
      | SOME (Value a) => waits env a m
      | NONE => raise No)
  | XFun (c, _, k, es) =>
      let val rest = length (code_pars c) - k
      in if m < rest then [] else passed env es (conditions_of true c (m - rest)) end
  | XCall (c, _, es) => passed env es (conditions c m)
  | XApp (f, es) => waits env f (length es + m)
  | XLet (v, a, b, _) => waits (Inttab.update (#id v, Value a) env) b m
  | XSeq (_, b, _) => waits env b m
  | XIf (_, b, c, _) => merge (waits env b m) (waits env c m)
  | XMatch (_, cs, _, _) => fold (fn {body, ...} => fn cs => merge cs (waits env body m)) cs []
  | _ => raise No)

(*Conditions on the parameters of a function are conditions on its arguments. Those that it has not got yet nobody knows.*)
and passed env es cs =
  fold (fn (i, m) => fn res => if i < length es then merge res (waits env (nth es i) m) else raise No) cs [];

fun params_env c : env = Inttab.make (map_index (fn (i, v: var) => (#id v, Parameter i)) (code_params c));

(*Repeats until nothing changes: the conditions only get more. A function that calls itself has to come to an end.*)
fun set i r =
 (Unsynchronized.change table (Inttab.update (i, r));
  work := Inttab.fold (fn (j, _) => cons j) (the_default Inttab.empty (Inttab.lookup (! users) i)) (! work));

fun rounds () =
  (case ! work of
    [] => ()
  | is =>
      let
        val _ = work := [];
        fun look i =
          (case the (Inttab.lookup (! table) i) of
            NONE => ()
          | SOME old =>
              let
                val (c, m) = the (Inttab.lookup (! asked) i);
                val e = code_body c;
                val env = params_env c;
                val _ = (asking := i; little := is_little i);
                val new = SOME (merge old (merge (calm env e) (if m = 0 then [] else waits env e m))) handle No => NONE;
                val _ = (asking := ~1; little := false);
              in if new = SOME old then () else set i new end);
        val _ = List.app look (Inttab.keys (Inttab.make_set is));
      in rounds () end);

(*Answers that ask for themselves: a function calls itself then, and has to come to an end. This is known only if it does so with a smaller
  argument, and not if it makes a function that does it.*)
val ended = Unsynchronized.ref (Symtab.empty: bool Symtab.table);   (*for the numbers of some functions: whether they come to an end together*)
fun settle () = if null (! work) then () else
  let
    val _ = rounds ();
    val good = Inttab.fold (fn (i, (c, _)) => if is_some (the (Inttab.lookup (! table) i)) then Inttab.update (i, c) else I) (! asked) Inttab.empty;
    val edges = Inttab.fold (fn (i, js) => if Inttab.defined good i then Inttab.fold (fn (j, made) => if Inttab.defined good j then cons (j, i, made) else I) js else I) (! users) [];
    val graph = Int_Graph.empty |> Inttab.fold (fn (i, _) => Int_Graph.new_node (i, ())) good |> fold (fn (j, i, _) => Int_Graph.add_edge (j, i)) edges;
    val making = Inttab.make_list (map_filter (fn (j, i, made) => if made then SOME (j, i) else NONE) edges);
    fun ends is =
      let
        val cs = Inttab.dest (Inttab.make (map (fn i => let val c = the (Inttab.lookup good i) in (code_id c, c) end) is));
        val group = commas (map (string_of_int o #1) cs);
      in
        (case Symtab.lookup (! ended) group of
          SOME b => b
        | NONE => let val b = Analysis.goes_down (map #2 cs) in Unsynchronized.change ended (Symtab.update (group, b)); b end)
      end;
    fun is_cycle is = (case is of [i] => member (op =) (Int_Graph.immediate_succs graph i) i | _ => true);
    fun is_bad is =
      is_little (hd is) orelse exists (fn j => exists (member (op =) is) (Inttab.lookup_list making j)) is orelse not (ends is);
    val stop = Int_Graph.strong_conn graph |> filter is_cycle |> filter is_bad |> flat;
  in if null stop then () else (List.app (fn i => set i NONE) stop; settle ()) end;
val _ = settle_now := settle;

fun setmp_little f c m = Unsynchronized.setmp little true (fn () => f c m) ();

(*A closure of c that has k arguments waits for m more: conditions on the values in it. For the tables, after everything is settled.*)
fun closure_conds c k m =
  let
    val rest = length (code_pars c) - k;
    val stored = length (code_env c) + Integer.sum (map par_size (take k (code_pars c)));
  in
    if m < rest then SOME []
    else
      (case Inttab.lookup (! table) (setmp_little key c (m - rest)) of
        SOME (SOME cs) => if forall (fn (i, _) => i < stored) cs then SOME cs else NONE
      | _ => NONE)
  end;


(* the direct way *)

(*Functions that only apply their arguments, like f #> g.*)
fun is_wiring c =
  let
    fun go e =
      (case e of XVar _ => true | XUnit => true | XTuple es => forall go es | XApp (f, es) => go f andalso forall go es | _ => false);
  in size_cx (code_body c) <= 12 andalso go (code_body c) end;

fun unwire e =
  (case e of
    XCall (c, _, es) =>
      if is_wiring c andalso forall Simp.atom es then
        let
          val tab = Inttab.make (map #id (code_params c) ~~ es);
          fun subst e = (case e of XVar v => the_default e (Inttab.lookup tab (#id v)) | _ => map_cx subst e);
          val _ = (goes (XCall (c, NONE, [])); comes (code_body c));
        in subst (code_body c) end
      else e
  | XLet (v, a, b, l) => XLet (v, a, unwire b, l)
  | _ => e);

(*Puts the value a of v to the only place where v is used, which has to be a call of v: x is what it gets there.*)
fun put_in v call e =
  let
    val count = Unsynchronized.ref 0;
    fun go e =
      (case e of
        XApp (XVar w, x :: rest) =>
          if eq_var (v, w) then
            (count := ! count + 1; goes_arguments 1;
              let val e' = call (go x) in if null rest then e' else XApp (e', map go rest) end)
          else map_cx go e
      | XVar w => if eq_var (v, w) then raise No else e
      | _ => map_cx go e);
    val e' = go e;
  in if ! count = 1 then e' else raise No end;

(*let g = fold f t; h = fold f u in h (g y): the same as fold f u (fold f t y), under some conditions.*)
fun direct (env: env) e : (cx * conds) option =
  (case e of
    XLet (v, a, b, l) =>
      let
        val start = ! booked;
        val (b', cs, found) =
          (case direct (Inttab.update (#id v, Value a) env) b of SOME (b', cs) => (b', cs, true) | NONE => (unwire b, [], false));
        val before = ! booked;
        fun leave () = if found then (booked := before; SOME (XLet (v, a, b', l), cs)) else (booked := start; NONE);
      in
        (case a of
          XCall (c, i, es) =>
            (case Direct.longer_of c of
              SOME c' =>
                (SOME (put_in v (fn x => XCall (c', i, es @ [x])) b', merge cs (merge (calm_list env es) (passed env es (conditions c 0))))
                  handle No => leave ())
            | NONE => leave ())
        | XApp (f as XVar _, es) =>
            (SOME (put_in v (fn x => XApp (f, es @ [x])) b', merge cs (merge (calm_list env es) (waits env f (length es)))) handle No => leave ())
        | _ => leave ())
      end
  | _ => NONE);

(*Looks for such places behind everything that has no effect. look: whether e is one.*)
fun places look env found e =
  (case e of
    XLet (v, a, b, l) =>
      (case look env e of
        SOME (e', cs) => found e e' cs
      | NONE =>
          (case try (calm env) a of
            SOME [] => XLet (v, a, places look (Inttab.update (#id v, Value a) env) found b, l)
          | _ => e))
  | XIf (a, b, c, l) => (case try (calm env) a of SOME [] => XIf (a, places look env found b, places look env found c, l) | _ => e)
  | XMatch (es, cs, k, l) =>
      if exists (exists reads_ref o #pats) cs orelse exists (fn a => not (Simp.atom a)) es then e
      else XMatch (es, map (fn {pats, body, line} => {pats = pats, body = places look env found body, line = line}) cs, k, l)
  | _ => e);

(*Looks only, and leaves the books as they are.*)
fun try_places look c found = let val old = ! booked; val _ = places look (params_env c) found (code_body c) in booked := old end;

val lazy_versions = Unsynchronized.ref (Inttab.empty: code Inttab.table);   (*by function: the version for functions that wait*)
fun lazy_of c = Inttab.lookup (! lazy_versions) (code_id c);

fun test params cs = foldr1 (fn (a, b) => XIf (a, b, XBool false, 0)) (map (fn (j, m) => XWaits (XVar (nth params j), m)) cs);

fun make_version (c as Code {id, name, owner, env, pars, ret, ty, loc, body}) =
  let
    val conds = Unsynchronized.ref ([]: conds);
    val penv = params_env c;
    val any = Unsynchronized.ref false;
    val _ = try_places direct c (fn e => fn _ => fn cs => (any := true; conds := merge (! conds) cs; e));
  in
    if not (! any) then NONE
    else if null (! conds) then
      (body := audit "taking the direct way" (K name) [! body] (fn () => places direct penv (fn _ => fn e' => fn _ => e') (! body)) single;
        SOME (id, (c, [])))
    else
      let
        val inst = Option.map (K IK) owner;
        val cs = sort (prod_ord int_ord int_ord) (! conds);
        val params = code_params c;
        val (env', tab) = fresh_list env Inttab.empty;
        fun par (P1 v) tab = let val (w, tab) = fresh v tab in (P1 w, tab) end
          | par (PN vs) tab = let val (ws, tab) = fresh_list vs tab in (PN ws, tab) end;
        val (pars', tab) = fold_map par pars tab;
        val c' = Code {id = new_id (), name = Elab.unique (name ^ "_direct"), owner = owner, env = env', pars = pars', ret = ret,
          body = Unsynchronized.ref XUnit, ty = Dump.TBad, loc = no_loc};
        val _ = Unsynchronized.change made_for (Inttab.update (code_id c', the_default id (Inttab.lookup (! made_for) id)));
        (*it calls itself as long as the functions stay the same*)
        fun self e =
          (case map_cx self e of
            e' as XCall (d, i, es) =>
              if code_id d = id andalso forall (fn (j, _) => (case nth es j of XVar v => eq_var (v, nth params j) | _ => false)) cs
              then XCall (c', i, es) else e'
          | e' => e');
        val old = ! body;
        val new = audit "taking the direct way" (K name) [old] (fn () => self (places direct penv (fn _ => fn e' => fn _ => e') old)) single;
        val Code {body = body', ...} = c';
        val _ = body' := rename tab new;
        val _ = body := audit "taking the direct way" (K name) [old]
          (fn () => places direct penv (fn e => fn _ => fn _ => (booked := Inttab.empty; XIf (test params cs, XCall (c', inst, map XVar params), e, 0))) old) single;
      in SOME (id, (c', cs)) end
  end;

(*The function without the last argument. If there is nothing in a place but functions that are put together, it answers c', which goes
  through the term when it gets this argument.*)
fun wait_for_last versions (c as Code {name, owner, pars, body, ...}) =
  (case Option.mapPartial (fn d => Inttab.lookup versions (code_id d)) (Direct.longer_of c) of
    NONE => ()
  | SOME (c', cs) =>
      let
        val y = new_var "y" RV false;
        (*it will be done again for each call: all but the way through the term itself has to be little*)
        fun does_little e =
          (case e of
            XLet (_, a, b, _) =>
              (case a of XCall (d, _, _) => code_id d = code_id c orelse is_some (try (setmp_little conditions d) 0) | _ => true) andalso does_little b
          | _ => true);
        fun look env e =
          let val start = ! booked in
            (case (direct env (Direct.hand (XVar y) e), try (calm env) e) of
              (SOME (XLet _, _), _) => NONE
            | (SOME (e', _), SOME cs') => if subset (op =) (cs', cs) andalso does_little e then SOME (e', cs) else NONE
            | _ => NONE) before booked := start
          end;
        val params = code_params c;
        val waiting = XFun (c', Option.map (K IK) owner, length pars, map XVar params);
        fun found e _ _ = if null cs then (goes e; waiting) else XIf (test params cs, waiting, e, 0);
        val old = ! body;
      in body := audit "waiting for the last argument" (K name) [old] (fn () => places look (params_env c) found old) single end);

(*How many arguments the tests in the program ask for, with those that follow from their conditions.*)
val numbers = Unsynchronized.ref ([]: int list);

fun run codes =
  let
    val versions = codes |> filter (is_some o Direct.longer_of) |> map_filter Direct.longer_of;
    val made = map_filter make_version versions;
    val _ = lazy_versions := Inttab.make (map_filter (fn (i, (c, cs)) => if null cs then NONE else SOME (i, c)) made);
    val _ = List.app (wait_for_last (Inttab.make made)) codes;
    (*what the tables need*)
    val ms = Unsynchronized.ref ([]: int list);
    fun tests e () = (case e of XWaits (_, m) => ms := insert (op =) m (! ms) | _ => (); fold_cx tests e ());
    val _ = List.app (fn c => tests (code_body c) ()) versions;
    val closures = Unsynchronized.ref (Inttab.empty: (code * int) Inttab.table);
    fun funs e () =
      (case e of
        XFun (c, _, k, _) => Unsynchronized.change closures (Inttab.map_default (code_id c, (c, k)) (fn (c, j) => (c, Int.min (j, k))))
      | _ => (); fold_cx funs e ());
    val _ = List.app (fn c => funs (code_body c) ()) codes;
    fun close done [] = done
      | close done (m :: rest) =
          let
            val _ = ! closures |> Inttab.dest |> List.app (fn (_, (c, k)) =>
              List.app (fn j => let val r = length (code_pars c) - j in if m >= r then setmp_little ask c (m - r) else () end)
                (k upto length (code_pars c) - 1));
            val _ = settle ();
            val more = ! closures |> Inttab.dest |> maps (fn (_, (c, k)) =>
              maps (fn j => map #2 (the_default [] (closure_conds c j m))) (k upto length (code_pars c) - 1));
          in close (m :: done) (filter_out (member (op =) (m :: done)) (distinct (op =) (rest @ more))) end;
    val _ = numbers := sort int_ord (close [] (! ms));
  in map #2 (Inttab.dest (! lazy_versions)) end;

end;
