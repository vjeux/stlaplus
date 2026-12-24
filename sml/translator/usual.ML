(*  Title:      usual.ML

At some places the same few functions are called nearly always. There a test comes first, whether it is one of them, and then a call that
the compiler knows. The list usual.txt has these places and functions, from measurements. The meaning does not depend on it.
*)

structure Usual =
struct

open Core Direct;

fun has_shape (P1 _, e) = (case e of XTuple _ => false | _ => true)
  | has_shape (PN vs, XTuple es) = length vs = length es
  | has_shape (PN vs, XUnit) = null vs
  | has_shape (PN _, _) = true;

(*The values that a closure has: the free variables of its function and its first k arguments.*)
fun closure_values c k f =
  map (fn i => XSel (i, f)) (1 upto length (code_env c) + Integer.sum (map par_size (take k (code_pars c))));

(*The call f es, if f is a closure of c with k arguments.*)
fun known_call (c, i, k) f es =
  let
    val pars = drop k (code_pars c);
    val n = length pars;
  in
    if length es < n orelse not (forall has_shape (pars ~~ take n es)) then NONE
    else
      SOME (Lift.bind_args pars (take n es) (fn xs => apply_rest (XCall (c, i, closure_values c k f @ xs)) (drop n es)))
  end;

(*Only looks whether there is such a call, and leaves the books as they are.*)
fun can_call t f es = let val old = ! booked in is_some (known_call t f es) before booked := old end;

(*Names for all arguments, in the order in which they are evaluated.*)
fun name_arguments es k =
  let
    fun name e = if Simp.atom e then (I, e) else let val t = Lift.temp () in (fn b => XLet (t, e, b, 0), XVar t) end;
    fun arg e =
      (case e of
        XTuple es => let val (fs, xs) = split_list (map name es) in (fn b => fold_rev I fs b, XTuple xs) end
      | _ => name e);
    val (fs, xs) = split_list (map arg es);
  in fold_rev I fs (k xs) end;

fun add_tests targets e =
  (case map_cx (add_tests targets) e of
    e' as XApp (f as XVar _, es) =>
      if not (exists (fn t => can_call t f es) targets) then e'
      else
        name_arguments es (fn es =>
          fold_rev (fn t as (c, i, k) => fn rest => (case known_call t f es of SOME call => XIf (XIs (f, c, i, k), call, rest, 0) | NONE => rest))
            targets (XApp (f, es)))
  | e' => e');


fun run fixed codes =
  let
    val names = Symtab.build (fold (fn c => Symtab.update (code_name c, c)) (filter_out (fn c => Inttab.defined fixed (code_id c)) codes));
    (*a function of a functor can only be named inside of it, where it is the one of the same instance*)
    fun target c (f, k) =
      (case Symtab.lookup names f of
        NONE => NONE
      | SOME d =>
          (case (code_owner d, code_owner c) of
            (NONE, _) => SOME (d, NONE, k)
          | (SOME f, SOME g) => if eq_fctor (f, g) then SOME (d, SOME IK, k) else NONE
          | _ => NONE));
  in
    codes |> List.app (fn c as Code {body, name, ...} =>
      let val targets = map_filter (target c) (Symtab.lookup_list (! often_called) (code_name c)) in
        if null targets then ()
        else let val e = ! body in body := audit "tests for the usual functions" (K name) [e] (fn () => add_tests targets e) single end
      end)
  end;

end;
