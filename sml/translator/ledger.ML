(*  Title:      ledger.ML

What becomes of the source. Every application, every raise, every handler and every text constant of the typed trees has its place
there. The applications have to be read by the translator; what comes after that is checked step by step (audit in core.ML). In the
end each raise, handler and text is in a function that is written, or in one that nothing calls, or the report names it.
*)

structure Ledger =
struct

open Core;

datatype kind = Applied | Raised | Handled | Constant of string;

fun kind_text k = (case k of Applied => "application" | Raised => "raise" | Handled => "handle" | Constant s => "text " ^ quote s);

fun key kind loc =
  (case kind of
    Constant s => "text " ^ s  (*it has no place in the output*)
  | Applied => place_key loc
  | k => kind_text k ^ " " ^ place_key loc);

val source = Unsynchronized.ref (Symtab.empty: (kind * Dump.loc * int) Symtab.table);

fun note kind loc =
  Unsynchronized.change source (Symtab.map_default (key kind loc, (kind, loc, 0)) (fn (k, l, n) => (k, l, n + 1)));


(* the typed trees *)

fun exp (e: Dump.exp) =
  (case e of
    Dump.Lit (l, conv, s, _) => if conv = "convString" then note (Constant (Elab.unescape s l)) l else ()
  | Dump.App (l, _, _, f, a) => (note Applied l; exp f; exp a)
  | Dump.If (_, a, b, c) => List.app exp [a, b, c]
  | Dump.Tup (_, _, es) => List.app exp es
  | Dump.Con (_, e) => exp e
  | Dump.Fn (_, _, ms) => List.app match ms
  | Dump.Let (_, ds, es) => (List.app dec ds; List.app exp es)
  | Dump.Seq (_, es) => List.app exp es
  | Dump.Raise (l, e) => (note Raised l; exp e)
  | Dump.Handle (l, e, ms) => (note Handled l; exp e; List.app match ms)
  | Dump.While (_, a, b) => (exp a; exp b)
  | Dump.Case (_, _, e, ms) => (exp e; List.app match ms)
  | Dump.And (_, a, b) => (exp a; exp b)
  | Dump.Or (_, a, b) => (exp a; exp b)
  | Dump.Rec (_, _, _, fs) => List.app (exp o #2) fs
  | Dump.List (_, _, es) => List.app exp es
  | Dump.Par (_, e) => exp e
  | _ => ())
and match (_, _, e) = exp e
and dec d =
  (case d of
    Dump.Val (_, bs) => List.app (fn (_, _, _, e) => exp e) bs
  | Dump.Fun (_, fs) => List.app (List.app (exp o #body) o #clauses) fs
  | Dump.Local (_, a, b) => (List.app dec a; List.app dec b)
  | Dump.Abstype (_, _, ds) => List.app dec ds
  | Dump.Do e => exp e
  | _ => ());

fun strdec d =
  (case d of
    Dump.Structure (_, ss) => List.app (strexp o #str) ss
  | Dump.Core d => dec d
  | Dump.SLocal (_, a, b) => (List.app strdec a; List.app strdec b))
and strexp s =
  (case s of
    Dump.Struct (_, ds) => List.app strdec ds
  | Dump.Fapp (_, _, _, _, s) => strexp s
  | Dump.Scon (_, _, s) => strexp s
  | Dump.Sid _ => ());

fun topdec d =
  (case d of
    Dump.Str d => strdec d
  | Dump.Functor (_, fs) => List.app (strexp o #body) fs
  | Dump.Signature _ => ());


(* the functions *)

fun places e =
  (case e of
    XRaise (_, l) => Symtab.update (key Raised l, ())
  | XHandle (_, v, _) => (case Inttab.lookup (! handler_places) (#id v) of SOME l => Symtab.update (key Handled l, ()) | NONE => I)
  | XStr s => Symtab.update (key (Constant s) {file = "", l1 = 0, p1 = 0, l2 = 0, p2 = 0}, ())
  | _ => I) #> fold_cx places e;

(*Why something is not there. The first reason that fits is the one.*)
val reasons: (string * (kind * Dump.loc -> bool)) list =
  let
    fun text p = (fn (Constant s, _) => p s | _ => false);
    fun inside (_, {file, p1, p2, ...}: Dump.loc) = exists (fn l => #file l = file andalso #p1 l <= p1 andalso p2 <= #p2 l) (! replaced);
    fun file names = (fn (_, l: Dump.loc) => member (op =) names (#file l));
  in
   [("name of a function of Poly/ML's runtime, which is called here", text (String.isPrefix "Poly")),
    ("name of a conversion of constants, which the translator does", text (String.isPrefix "conv")),
    ("in a function that the runtime has instead", inside),
    ("heading in the file that loads the others", file ["ROOT.ML", "ROOT0.ML"]),
    ("behind a test that is switched off in the library (if true)", file ["./basis/InitialBasis.ML"]),
    ("for calls of C functions", file ["./basis/Foreign.sml", "./basis/ForeignMemory.sml"]),
    ("argument of the process that wrote the trees", file [""])]
  end;

(*written: functions of the output; others: functions that nothing calls; skipped: parts of the library that do not start.
  Answers how many have no reason.*)
fun report message written others skipped =
  let
    val [out, idle, skip] = map (fn es => fold places es Symtab.empty) [written, others, skipped];
    val all = Symtab.dest (! source);
    val without =
      Symtab.dest (Symtab.make_list (! dropped)) |> map (fn (reason, es) =>
        let val tab = fold places es Symtab.empty in (reason, fn (x, _) => Symtab.defined tab x) end);
    fun kinds what p =
      let
        val mine = filter (p o #1 o #2) all;
        fun take _ [] = []
          | take [] rest = [("WITHOUT A REASON", rest)]
          | take ((reason, q) :: more) rest = let val (yes, no) = List.partition q rest in (if null yes then [] else [(reason, yes)]) @ take more no end;
        val parts = mine |> take
         ([("read, and then followed step by step", Symtab.defined (! seen) o #1), ("a declaration for the translator (overloading)", Symtab.defined (! followed) o #1),
           ("in the output", Symtab.defined out o #1), ("in a function that nothing calls", Symtab.defined idle o #1),
           ("in a part of the library that does not start", Symtab.defined skip o #1)] @ without @
          map (fn (reason, q) => (reason, fn (_, (k, l, _)) => q (k, l))) reasons);
        val _ = message (what ^ ": " ^ string_of_int (length mine) ^ " in the source");
        val _ = List.app (fn (reason, xs) => message ("  " ^ string_of_int (length xs) ^ " " ^ reason)) parts;
        val lost = maps (fn ("WITHOUT A REASON", xs) => xs | _ => []) parts;
        val _ = lost |> List.app (fn (_, (k, l, _)) => message ("    " ^ kind_text k ^ " at " ^ #file l ^ ":" ^ string_of_int (#l1 l)));
      in length lost end;
  in
    kinds "applications" (fn Applied => true | _ => false) + kinds "raise" (fn Raised => true | _ => false) + kinds "handle" (fn Handled => true | _ => false) +
      kinds "texts" (fn Constant _ => true | _ => false)
  end;

end;
