(*  Title:      unused.ML

Arguments that a function does not use: the caller gives () for them, so that nothing is loaded or kept for their sake.
*)

structure Unused =
struct

open Core;

(*Variables whose value matters.*)
val used = Unsynchronized.ref (Inttab.empty: Inttab.set);
fun is_used (v: var) = Inttab.defined (! used) (#id v);

(*Nobody notices when such an expression is not evaluated.*)
fun pure e =
  (case e of
    XSel (_, e) => pure e
  | XCon (_, es) => forall pure es
  | XTuple es => forall pure es
  | XList es => forall pure es
  | XFun (_, _, _, es) => forall pure es
  | _ => Simp.atom e);

(*The arguments that belong to the first parameters of a function.*)
fun with_params c es = map (fn (e, v) => (e, is_used v orelse not (pure e))) (es ~~ take (length es) (code_params c));

(*An argument for a parameter that is not used is no use either, so this goes round until nothing new comes.*)
fun find codes =
  let
    val more = Unsynchronized.ref true;
    fun go e () =
      (case e of
        XVar v => if is_used v then () else (more := true; Unsynchronized.change used (Inttab.update (#id v, ())))
      | XLet (v, a, b, _) => (if is_used v orelse not (pure a) then go a () else (); go b ())
      | XCall (c, _, es) => List.app (fn (e, u) => if u then go e () else ()) (with_params c es)
      | XFun (c, _, _, es) => List.app (fn (e, u) => if u then go e () else ()) (with_params c es)
      | _ => fold_cx go e ());
    fun rounds () = if ! more then (more := false; List.app (fn c => go (code_body c) ()) codes; rounds ()) else ();
  in rounds () end;

fun nothing (v: var) = (case #rep v of RB => XBool false | _ => XUnit);

fun drop_unused e =
  let
    fun args c es = map2 (fn (e, u) => fn v => if u then drop_unused e else (drop_value "an argument that the function does not use" e; nothing v))
      (with_params c es) (take (length es) (code_params c));
  in
    (case e of
      XLet (v, a, b, l) => if is_used v orelse not (pure a) then XLet (v, drop_unused a, drop_unused b, l)
        else (drop_value "in a value that nothing uses" a; drop_unused b)
    | XCall (c, i, es) => XCall (c, i, args c es)
    | XFun (c, i, k, es) => XFun (c, i, k, args c es)
    | _ => map_cx drop_unused e)
  end;

fun run codes = (find codes; codes |> List.app (fn c as Code {body, ...} =>
  let val e = ! body in body := audit "removing unused arguments" (K (code_name c)) [e] (fn () => drop_unused e) single end));

end;
