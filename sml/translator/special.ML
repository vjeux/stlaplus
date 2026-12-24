(*  Title:      special.ML

Functions like fold get most of their functions from places where the translator knows them: fold (fold_atyps f) Ts y. For the pairs that
matter there is a copy of fold that calls the known function itself, instead of an unknown one, and that gets the values of the function
instead of the function: fold_with_fold_atyps f Ts y. So the function is never made, and the compiler sees through the calls.
The list usual.txt has these pairs, from measurements. The meaning does not depend on it.
*)

structure Special =
struct

open Core;

(*Versions of a function count like the function itself.*)
fun base n = (case try (unsuffix "_direct") n of SOME m => base m | NONE => (case try (unsuffix "_more") n of SOME m => base m | NONE => n));
val families = Unsynchronized.ref (Inttab.empty: string Inttab.table);   (*for copies: the name of the first one*)
fun family c = (case Inttab.lookup (! families) (code_id c) of SOME n => n | NONE => base (code_name c));

fun is_listed c (d, k) = member (op =) (Symtab.lookup_list (! Direct.often_known) (family c)) (base (code_name d), k);


(* which functions *)

(*Parameter number j of c is a value of its own, not a part of a tuple.*)
fun is_single c j =
  let
    fun go i (P1 _ :: ps) = i = j orelse go (i + 1) ps
      | go i (PN vs :: ps) = go (i + length vs) ps
      | go _ [] = false;
    val n = length (code_env c);
  in j < n orelse go n (code_pars c) end;

(*Other names of the parameter: a clause of a match can give it one.*)
type aliases = Inttab.set Unsynchronized.ref;
fun is_alias (vs: aliases) e = (case e of XVar w => Inttab.defined (! vs) (#id w) | _ => false);
fun add_alias (vs: aliases) (v: var) = vs := Inttab.update (#id v, ()) (! vs);

(*Places of the parameter in a match, if its clauses only give it names, and there is something else to match.*)
fun columns vs (XMatch (es, cs, _, _)) =
      let
        val js = map_index I es |> filter (is_alias vs o #2) |> map #1;
        fun name j {pats, body = _, line = _} = (case nth pats j of PVar w => (add_alias vs w; true) | PWild => true | _ => false);
      in if length js < length es andalso forall (fn j => forall I (map (name j) cs)) js then SOME js else NONE end
  | columns _ _ = SOME [];

(*Whether c does nothing with this parameter but to call it, and to hand it on, to itself or to other functions of this kind. The answer
  has all of these functions.*)
val chains = Unsynchronized.ref (Inttab.empty: code list option Inttab.table);
fun chain c j =
  let
    val key = code_id c * 64 + j;
    exception No;
    fun visit (c, j) seen =
      if exists (fn (d, i) => code_id d = code_id c andalso i = j) seen then seen
      else if not (is_single c j) orelse size_cx (code_body c) > 400 then raise No
      else
        let
          val vs: aliases = Unsynchronized.ref Inttab.empty;
          val _ = add_alias vs (nth (code_params c) j);
          val is_it = is_alias vs;
          fun hand d es seen = fold (fn (i, a) => if is_it a then visit (d, i) else go a) (map_index I es) seen
          and go e =
            (case e of
              XVar _ => if is_it e then raise No else I
            | XMatch (es, cs, _, _) =>
                (case columns vs e of
                  NONE => raise No
                | SOME _ => fold go (filter_out is_it es) #> fold (go o #body) cs)
            | XApp (f, es) => (if is_it f then I else go f) #> fold go es
            | XWaits (f, _) => if is_it f then I else go f
            | XCall (d, _, es) => hand d es
            | XFun (d, _, _, es) => hand d es
            | _ => fold_cx go e);
        in go (code_body c) ((c, j) :: seen) end;
  in
    if j >= 64 then NONE
    else
      (case Inttab.lookup (! chains) key of
        SOME r => r
      | NONE =>
          let val r = SOME (map #1 (visit (c, j) [])) handle No => NONE
          in Unsynchronized.change chains (Inttab.update (key, r)); r end)
  end;


(* copies *)

val copies = Unsynchronized.ref (Symtab.empty: code Symtab.table);         (*by what they are for*)
val copies_by = Unsynchronized.ref (Inttab.empty: code list Inttab.table);  (*by function*)
fun copies_of c = rev (Inttab.lookup_list (! copies_by) (code_id c));

fun last_name n = List.last (space_explode "." n);

(*c, called from a function of the functor `from`, gets d with instance i and k arguments as parameter number j. How the body of c sees i.*)
fun inner_inst from (c, ci) (d, i) =
  (case (code_owner d, code_owner c) of
    (NONE, _) => SOME NONE
  | (SOME _, NONE) => if is_none from then SOME i else NONE
  | (SOME f, SOME g) => if eq_fctor (f, g) andalso Program.inst_key i = Program.inst_key ci then SOME (SOME IK) else NONE);

(*The call of d with instance i, that has the values vals for its first k arguments already, with es.*)
fun call_known (d, i, k) vals es =
  let
    val pars = drop k (code_pars d);
    val n = length pars;
    val _ = goes_arguments (Int.min (n, length es));
  in
    if length es < n then Lift.bind_args (take (length es) pars) es (fn xs => XFun (d, i, k + length es, vals @ xs))
    else
      let val (es1, es2) = chop n es
      in Lift.bind_args pars es1 (fn xs => Direct.apply_rest (XCall (d, i, vals @ xs)) es2) end
  end;

(*Whether d with these values waits for m more, see waits.ML.*)
fun waits_known (d, k) vals m =
  (case Waits.closure_conds d k m of
    NONE => XBool false
  | SOME [] => XBool true
  | SOME cs => foldr1 (fn (a, b) => XIf (a, b, XBool false, 0)) (map (fn (i, m) => XWaits (nth vals i, m)) cs));

fun copy (c, j) (d, i, k) =
  let
    val key = space_implode " " [string_of_int (code_id c), string_of_int j, string_of_int (code_id d), Program.inst_key i, string_of_int k];
  in
    (case Symtab.lookup (! copies) key of
      SOME c' => c'
    | NONE =>
        let
          val Code {id, name, owner, env, pars, ret, body, ...} = c;
          val v = nth (code_params c) j;
          val news = map (fn w: var => new_var (#name w) (#rep w) (#imm w)) (take (length (code_env d) + Integer.sum (map par_size (take k (code_pars d)))) (code_params d));
          fun put vs = maps (fn w => if eq_var (v, w) then news else [w]) vs;
          val tab = Inttab.empty;
          val (env', tab) = fresh_list (put env) tab;
          fun par (P1 w) tab =
                if eq_var (v, w) then let val (ws, tab) = fresh_list news tab in (map P1 ws, tab) end
                else let val (w', tab) = fresh w tab in ([P1 w'], tab) end
            | par (PN vs) tab = let val (ws, tab) = fresh_list vs tab in ([PN ws], tab) end;
          val (pars', tab) = fold_map par pars tab;
          val c' = Code {id = new_id (), name = Elab.unique (name ^ "_with_" ^ last_name (code_name d)), owner = owner, env = env', pars = flat pars', ret = ret,
            body = Unsynchronized.ref XUnit, ty = Dump.TBad, loc = no_loc};
          val _ =
           (Unsynchronized.change made_for (Inttab.update (code_id c', the_default id (Inttab.lookup (! made_for) id)));
            Unsynchronized.change families (Inttab.update (code_id c', family c));
            Unsynchronized.change copies (Symtab.update (key, c'));
            Unsynchronized.change copies_by (Inttab.map_default (id, []) (cons c')));
          val known = (d, i, k);
          val vals = map XVar news;
          val vs: aliases = Unsynchronized.ref Inttab.empty;
          val _ = add_alias vs v;
          val is_it = is_alias vs;
          fun without js xs = map_index I xs |> filter_out (fn (j, _) => member (op =) js j) |> map #2;
          fun go e =
            (case e of
              XApp (f, es) => if is_it f then call_known known vals (map go es) else map_cx go e
            | XIf (a, b, c, l) =>
                (case go a of
                  XBool true => (goes c; go b)
                | XBool false => (goes b; go c)
                | a' => XIf (a', go b, go c, l))
            | XWaits (f, m) => if is_it f then waits_known (d, k) vals m else map_cx go e
            | XCall (c2, i2, es) =>
                (case find_index is_it es of
                  ~1 => map_cx go e
                | n => go (XCall (copy (c2, n) known, i2, take n es @ vals @ drop (n + 1) es)))
            | XFun (c2, i2, k2, es) =>
                (case find_index is_it es of
                  ~1 => map_cx go e
                | n =>
                    let val k2' = if n < length (code_env c2) then k2 else k2 - 1 + length vals
                    in go (XFun (copy (c2, n) known, i2, k2', take n es @ vals @ drop (n + 1) es)) end)
            | XMatch (es, cs, l, b) =>
                (case columns vs e of
                  SOME (js as _ :: _) =>
                    XMatch (map go (without js es), map (fn {pats, body, line} => {pats = without js pats, body = go body, line = line}) cs, l, b)
                | _ => map_cx go e)
            | _ => map_cx go e);
          val old = ! body;
          val new = audit "copies for known functions" (K (code_name c')) [old] (fn () => go old) single;
          val Code {body = body', ...} = c';
          val _ = body' := rename tab new;
        in c' end)
  end;


(* calls *)

fun occurs v e = exists_cx (fn XVar w => eq_var (v, w) | _ => false) e
and exists_cx p e = p e orelse fold_cx (fn e => fn b => b orelse exists_cx p e) e false;

(*Calls of such functions with a function that is made at this place, or before it (env: variables for these).*)
fun calls env from e =
  (case e of
    XLet (v, a, b, l) =>
      (case calls env from a of
        a' as XFun (d, i, k, vals) =>
          if forall Simp.atom vals then
            let val b' = calls (Inttab.update (#id v, (d, i, k, vals)) env) from b
            in if occurs v b' then XLet (v, a', b', l) else (goes a'; b') end
          else XLet (v, a', calls env from b, l)
      | a' => XLet (v, a', calls env from b, l))
  | _ =>
      (case map_cx (calls env from) e of
        e' as XCall (c, i, es) => call env from c i es (fn (c, es, _) => XCall (c, i, es)) e'
      | e' as XFun (c, i, k, es) => call env from c i es (fn (c, es, n) => XFun (c, i, if n < 0 then k else k - 1 + n, es)) e'
      | e' as XApp (XVar v, es) =>
          (case Inttab.lookup env (#id v) of
            SOME (d, i, k, vals) => call_known (d, i, k) vals es
          | NONE => e')
      | e' => e'))

and call env from c i es make e =
  let
    fun known a =
      (case a of
        XFun f => SOME (f, true)
      | XVar v => Option.map (rpair false) (Inttab.lookup env (#id v))
      | _ => NONE);
    fun try_at (j, a) =
      (case known a of
        SOME ((d, i', k, vals), here) =>
          (case (inner_inst from (c, i) (d, i'), chain c j) of
            (SOME i'', SOME cs) =>
              if exists (fn c => is_listed c (d, k)) cs then
                let
                  val c' = copy (c, j) (d, i'', k);
                  val _ = if here then goes (XFun (d, NONE, 0, [])) else ();
                in SOME (calls_again env from (make (c', take j es @ vals @ drop (j + 1) es, if j < length (code_env c) then ~1 else length vals))) end
              else NONE
          | _ => NONE)
      | _ => NONE);
  in (case get_first try_at (map_index I es) of SOME e' => e' | NONE => e) end

(*Another argument can be such a function, too. Everything inside is done already.*)
and calls_again env from e =
  (case e of
    XCall (c, i, es) => call env from c i es (fn (c, es, _) => XCall (c, i, es)) e
  | XFun (c, i, k, es) => call env from c i es (fn (c, es, n) => XFun (c, i, if n < 0 then k else k - 1 + n, es)) e
  | _ => e);

(*This can be done again when there are new calls. The answer has the new copies.*)
fun run fixed codes =
  let
    val old = ! copies;
    val _ = codes |> List.app (fn c as Code {body, name, ...} =>
      if Inttab.defined fixed (code_id c) then ()
      else let val e = ! body in body := audit "calls of copies" (K name) [e] (fn () => calls Inttab.empty (code_owner c) e) single end);
    (*in the copies, too, until there are no new ones*)
    fun again done =
      (case filter_out (fn (_, c) => Inttab.defined done (code_id c)) (Symtab.dest (! copies)) of
        [] => ()
      | new =>
         (new |> List.app (fn (_, c as Code {body, name, ...}) =>
            let val e = ! body in body := audit "calls of copies" (K name) [e] (fn () => calls Inttab.empty (code_owner c) e) single end);
          again (fold (fn (_, c) => Inttab.update (code_id c, ())) new done)));
    val _ = again (Symtab.fold (fn (_, c) => Inttab.update (code_id c, ())) old Inttab.empty);
  in map #2 (filter_out (fn (key, _) => Symtab.defined old key) (Symtab.dest (! copies))) end;

end;
