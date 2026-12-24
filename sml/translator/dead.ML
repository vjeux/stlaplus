(*  Title:      dead.ML

What comes after an expression that always raises an exception is never reached. It goes away: there are no values that it could
work with.
*)

structure Dead =
struct

open Core;

fun always_raises e =
  (case e of
    XRaise _ => true
  | XLet (_, _, b, _) => always_raises b
  | XSeq (_, b, _) => always_raises b
  | XIf (_, b, c, _) => always_raises b andalso always_raises c
  | XMatch (_, cs, _, _) => forall (always_raises o #body) cs
  | XHandle (a, _, b) => always_raises a andalso always_raises b
  | _ => false);

fun cut e =
  let
    fun never es = List.app (drop_part "after an expression that always raises") es;
    fun first a parts rest = let val a = cut a in if always_raises a then (never parts; a) else rest a end;
    (*all of them are evaluated, from left to right, and then something happens with their values; node: the same without them*)
    fun all es node make =
      let val es = map cut es in
        (case find_index always_raises es of
          ~1 => make es
        | i =>
            (never (node @ drop (i + 1) es);
              fold_rev (fn a => fn b => if Simp.atom a then (never [a]; b) else XSeq (a, b, 0)) (take i es) (nth es i)))
      end;
  in
    (case e of
      XCon (c, es) => all es [] (fn es => XCon (c, es))
    | XTuple es => all es [] XTuple
    | XList es => all es [] XList
    | XSel (i, a) => first a [] (fn a => XSel (i, a))
    | XApp (f, es) => all (f :: es) [XApp (XUnit, map (K XUnit) es)] (fn es => XApp (hd es, tl es))
    | XLet (v, a, b, l) => first a [b] (fn a => XLet (v, a, cut b, l))
    | XSeq (a, b, l) => first a [b] (fn a => XSeq (a, cut b, l))
    | XIf (a, b, c, l) => first a [b, c] (fn a => XIf (a, cut b, cut c, l))
    | XWhile (a, b) => first a [XWhile (XUnit, b)] (fn a => XWhile (a, cut b))
    | XMatch (es, cs, k, l) =>
        all es [XMatch ([], cs, k, l)] (fn es => XMatch (es, map (fn {pats, body, line} => {pats = pats, body = cut body, line = line}) cs, k, l))
    | XRaise (a, l) => first a [XRaise (XUnit, l)] (fn a => XRaise (a, l))
    | XHandle (a, v, b) => XHandle (cut a, v, cut b)
    | XPrim (n, t, es) => all es [XPrim (n, t, [])] (fn es => XPrim (n, t, es))
    | XExn (i, n, a) => all [i, a] [] (fn es => XExn (hd es, n, List.last es))
    | XSet (t, i, a) => first a [XSet (t, i, XUnit)] (fn a => XSet (t, i, a))
    | XCall (c, i, es) => all es [XCall (c, i, [])] (fn es => XCall (c, i, es))
    | XFun (c, i, k, es) => all es [XFun (c, i, k, [])] (fn es => XFun (c, i, k, es))
    | XArg (p, es) => all es [XArg (p, [])] (fn es => XArg (p, es))
    | _ => e)
  end;

fun run codes = codes |> List.app (fn c as Code {body, ...} =>
  let val e = ! body in body := audit "removing what is never reached" (K (code_name c)) [e] (fn () => cut e) single end);

end;
