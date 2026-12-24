(*  Title:      direct.ML

A function that answers a function is often called with one argument more than it takes. For this there is a second version of it that
takes that argument, too, and hands it to whatever it would have answered: so a function that is needed only once is never made.
*)

structure Direct =
struct

open Core;


(* the list *)

(*A line "+ f n" says that f, when it has n arguments already, is often called with one more than it takes; a line "g f n" that g often
  calls f, which has n arguments, and does not know that it does; a line "* g f n" that g often gets f, and calls it.*)
val often_more = Unsynchronized.ref (Symtab.empty: Symtab.set);
val often_called = Unsynchronized.ref (Symtab.empty: (string * int) list Symtab.table);
val often_known = Unsynchronized.ref (Symtab.empty: (string * int) list Symtab.table);

fun read_usual file =
  (case try File.read (Path.explode file) of
    NONE => ()
  | SOME s =>
      split_lines s |> List.app (fn l =>
        (case space_explode " " l of
          ["+", f, _] => Unsynchronized.change often_more (Symtab.update (f, ()))
        | ["*", g, f, n] => Unsynchronized.change often_known (Symtab.map_default (g, []) (cons (f, the (Int.fromString n))))
        | [g, f, n] => Unsynchronized.change often_called (Symtab.map_default (g, []) (fn fs => fs @ [(f, the (Int.fromString n))]))
        | _ => ())));


(* versions with one argument more *)

val longer = Unsynchronized.ref (Inttab.empty: code Inttab.table);     (*by function*)
fun longer_of c = Inttab.lookup (! longer) (code_id c);

(*What an expression can answer.*)
fun answers e =
  (case e of
    XLet (_, _, b, _) => answers b
  | XSeq (_, b, _) => answers b
  | XIf (_, b, c, _) => answers b @ answers c
  | XMatch (_, cs, _, _) => maps (answers o #body) cs
  | _ => [e]);

(*An argument that can be handed over as one value, and that may as well be evaluated before the first call.*)
fun is_single e = (case e of XTuple _ => false | XUnit => false | _ => Simp.simple e);

fun apply_code c i k es x =
  (*c has k arguments with the values es and gets x*)
  let val pars = drop k (code_pars c)
  in Lift.bind_args [hd pars] [x] (fn xs => if length pars = 1 then XCall (c, i, es @ xs) else XFun (c, i, k + 1, es @ xs)) end;

(*Hands the variable y to the function that e answers. Everything in e happens before, as it does without this.*)
fun hand y e =
  (case e of
    XLet (v, a, b, l) => XLet (v, a, hand y b, l)
  | XSeq (a, b, l) => XSeq (a, hand y b, l)
  | XIf (a, b, c, l) => XIf (a, hand y b, hand y c, l)
  | XMatch (es, cs, k, l) => XMatch (es, map (fn {pats, body, line} => {pats = pats, body = hand y body, line = line}) cs, k, l)
  | XRaise _ => e
  | XFun (c, i, k, es) => apply_code c i k es y
  | XCall (c, i, es) => (case longer_of c of SOME c' => XCall (c', i, es @ [y]) | NONE => Lift.short_cut (XApp (e, [y])))
  | XApp (f, es) => XApp (f, es @ [y])
  | _ => XApp (e, [y]));

(*Calls of a known function with more arguments than it takes.*)
fun call_longer e =
  (case map_cx call_longer e of
    e' as XApp (XCall (c, i, es), a :: rest) =>
      (case (longer_of c, is_single a) of
        (SOME c', true) => (goes_arguments 1; if null rest then XCall (c', i, es @ [a]) else XApp (XCall (c', i, es @ [a]), rest))
      | _ => e')
  | e' => e');

(*The answer of a known function gets the arguments that are left. If this function only makes another one, that is called itself.*)
fun apply_rest e [] = e
  | apply_rest e es = call_longer (Lift.short_cut (XApp (e, es)));

(*This can be done again when there are new calls: it makes the versions that are not there yet.*)
fun make_longer fixed codes =
  let
    val table = Inttab.make (map (fn c => (code_id c, c)) (filter_out (fn c => Inttab.defined fixed (code_id c)) codes));
    fun find c = Inttab.lookup table (code_id c);
    (*who gets one: functions that are called like this somewhere, and those that they call to get their own answer*)
    val wanted = Unsynchronized.ref (Inttab.empty: code Inttab.table);
    fun want c =
      if Inttab.defined (! wanted) (code_id c) orelse is_some (longer_of c) orelse is_none (find c) then ()
      else
       (Unsynchronized.change wanted (Inttab.update (code_id c, c));
        List.app (fn XCall (d, _, _) => want d | _ => ()) (answers (code_body c)));
    fun look e () =
      (case e of
        XApp (XCall (c, _, _), a :: _) => if is_single a then want c else ()
      | _ => ();
      fold_cx look e ());
    val _ = List.app (fn c => (look (code_body c) (); if Symtab.defined (! often_more) (code_name c) then want c else ())) codes;
    (*it is of use only if a function is made, or an unknown one called*)
    fun useful found =
      let
        fun is_useful (_, c) =
          answers (code_body c) |> exists (fn XFun _ => true | XApp _ => true
            | XCall (d, _, _) => Inttab.defined found (code_id d) orelse is_some (longer_of d) | _ => false);
        val found' = Inttab.make (filter is_useful (Inttab.dest (! wanted)));
      in if Inttab.size found' = Inttab.size found then found else useful found' end;
    val found = useful Inttab.empty;
    fun new (Code {id, name, owner, env, pars, ...}) =
      let
        val y = new_var "y" RV false;
        val (env', tab) = fresh_list env Inttab.empty;
        fun par (P1 v) tab = let val (w, tab) = fresh v tab in (P1 w, tab) end
          | par (PN vs) tab = let val (ws, tab) = fresh_list vs tab in (PN ws, tab) end;
        val (pars', tab) = fold_map par pars tab;
        val c' = Code {id = new_id (), name = Elab.unique (name ^ "_more"), owner = owner, env = env', pars = pars' @ [P1 y], ret = RV,
          body = Unsynchronized.ref XUnit, ty = Dump.TBad, loc = no_loc};
        val _ = Unsynchronized.change made_for (Inttab.update (code_id c', the_default id (Inttab.lookup (! made_for) id)));
      in (c', (tab, XVar y)) end;
    val made = map (fn (id, c) => (id, c, new c)) (Inttab.dest found);
    val _ = made |> List.app (fn (id, _, (c', _)) => Unsynchronized.change longer (Inttab.update (id, c')));
    val _ = made |> List.app (fn (_, c, (Code {body, name, ...}, (tab, y))) =>
      let val e = code_body c
      in body := audit "handing over one argument more" (K name) [e] (fn () => hand y (rename tab e)) single end);
  in map (fn (_, _, (c', _)) => c') made end;


(*fixed: functions that have to stay as they are*)
fun run fixed codes =
  let
    val new = make_longer fixed codes;
    val _ = codes @ new |> List.app (fn Code {body, name, ...} =>
      let val e = ! body in body := audit "handing over one argument more" (K name) [e] (fn () => call_longer e) single end);
  in new end;

end;
