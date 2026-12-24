(*  Title:      tests/shapes.ML

Random programs about the shape of data: datatypes, tuples and records of many forms, patterns that take them apart, equality,
functors whose argument has a type that they do not know, exceptions with arguments, references that change between two applications.
*)

structure Shapes =
struct

open Programs;

datatype ty =
  Base of string
| Opt of ty | List of ty | Ref of ty | Box of ty | Two of ty * ty
| Tup of ty list | Rec of (string * ty) list
| Dt of string;                                      (*a datatype of the program*)

val constants =
 [("int", ["0", "1", "~1", "7", "1073741823", "1073741824", "~1073741825", "18446744073709551616", "340282366920938463463374607431768211456"]),
  ("bool", ["true", "false"]), ("string", ["\"\"", "\"a\"", "\"ab\"", "\"b\\000\"", "\"a\\255\""]), ("char", ["#\"a\"", "#\"\\000\"", "#\"\\255\""]),
  ("word", ["0w0", "0w1", "0wx7FFFFFFF"]), ("unit", ["()"])];
fun constant b = pick (the (AList.lookup (op =) constants b));

val names = Unsynchronized.ref 0;
fun fresh s = s ^ string_of_int (Unsynchronized.inc names);
val datatypes = Unsynchronized.ref ([]: (string * (string * ty option) list) list);
val shows = Unsynchronized.ref ([]: (string * string) list);     (*functions that write values, by types*)
val lines = Unsynchronized.ref ([]: string list);                (*of the program, the last one first*)
val functors = Unsynchronized.ref ([]: string list);
fun put s = lines := s :: ! lines;
fun list f l = commas (map f l);
fun paren s = "(" ^ s ^ ")";
fun many percent = chance percent;


(* types *)

fun some_type depth refs =
  let val sub = fn () => some_type (depth - 1) refs in
    (case (if depth <= 0 then below 8 else below 18) of
      0 => Base "int" | 1 => Base "int" | 2 => Base "bool" | 3 => Base "string" | 4 => Base "char" | 5 => Base "word" | 6 => Base "unit" | 7 => Base "int"
    | 8 => Opt (sub ())
    | 9 => List (sub ())
    | 10 => Box (sub ())
    | 11 => Two (sub (), sub ())
    | 12 => Rec (map (fn l => (l, sub ())) (take (between 2 4) (shuffle ["a", "b", "c", "name", "pos", "b1", "x"])))
    | 13 => if refs andalso many 40 then Ref (sub ()) else Base "int"
    | n =>
        if n <= 15 then Tup (times (if many 90 then pick [2, 2, 3, 4] else pick [8, 9, 11]) (fn _ => sub ()))
        else (case ! datatypes of [] => Base "int" | l => Dt (#1 (pick l))))
  end;

fun text ty =
  (case ty of
    Base b => b
  | Opt t => paren (text t) ^ " option" | List t => paren (text t) ^ " list" | Ref t => paren (text t) ^ " Unsynchronized.ref" | Box t => paren (text t) ^ " box"
  | Two (t, u) => paren (text t ^ ", " ^ text u) ^ " two"
  | Tup ts => paren (space_implode " * " (map (paren o text) ts))
  | Rec fs => "{" ^ list (fn (l, t) => l ^ ": " ^ text t) fs ^ "}"
  | Dt d => d);

(*The function that writes values of a type. New ones become lines of the program.*)
fun show ty =
  (case (ty, AList.lookup (op =) (! shows) (text ty)) of
    (Base b, _) => the (AList.lookup (op =) [("int", "string_of_int"), ("bool", "Bool.toString"), ("string", "show_string"), ("char", "show_char"), ("word", "Word.toString"), ("unit", "show_unit")] b)
  | (Dt d, _) => "show_" ^ d
  | (_, SOME f) => f
  | _ =>
      let
        val f = fresh "show";
        val _ = shows := (text ty, f) :: ! shows;
        fun vars l = map_index (fn (i, _) => "x" ^ string_of_int i) l;
      in
        put ("fun " ^ f ^
          (case ty of
            Opt t => " NONE = \"-\" | " ^ f ^ " (SOME x) = \"+\" ^ " ^ show t ^ " x"
          | List t => " l = \"[\" ^ commas (map " ^ show t ^ " l) ^ \"]\""
          | Ref t => " r = \"!\" ^ " ^ show t ^ " (! r)"
          | Box t => " x = show_box " ^ show t ^ " x"
          | Two (t, u) => " x = show_two " ^ show t ^ " " ^ show u ^ " x"
          | Tup ts => " (" ^ commas (vars ts) ^ ") = \"(\" ^ commas [" ^ commas (map2 (fn t => fn x => show t ^ " " ^ x) ts (vars ts)) ^ "] ^ \")\""
          | Rec fs =>
              " {" ^ commas (map2 (fn (l, _) => fn x => l ^ " = " ^ x) fs (vars fs)) ^ "} = \"{\" ^ commas [" ^
                commas (map2 (fn (_, t) => fn x => show t ^ " " ^ x) fs (vars fs)) ^ "] ^ \"}\""
          | _ => raise Match) ^ ";"); f
      end);

fun constructors ty =
  (case ty of
    Box t => [("Nobox", NONE), ("Box", SOME t), ("Pair", SOME (Tup [t, t])), ("Boxes", SOME (List (Box t)))]
  | Two (t, u) => [("One", SOME t), ("Other", SOME u), ("Both", SOME (Tup [t, u])), ("Swap", SOME (Two (u, t)))]
  | Dt d => the (AList.lookup (op =) (! datatypes) d)
  | _ => raise Match);


(* values and patterns *)

fun construct depth (c, NONE) = c
  | construct depth (c, SOME t) =
      if (case t of Tup _ => true | _ => false) andalso many 25 then
        let val w = fresh "w" in "(let val " ^ w ^ " = " ^ value depth t ^ " in " ^ c ^ " " ^ w ^ " end)" end
      else if many 10 then "(hd (map " ^ c ^ " [" ^ value depth t ^ "]))"
      else "(" ^ c ^ " " ^ value depth t ^ ")"

and value depth ty =
  (case ty of
    Base b => constant b
  | Opt t => if depth <= 0 orelse many 30 then "NONE" else "(SOME " ^ value (depth - 1) t ^ ")"
  | List t =>
      if depth <= 0 orelse many 20 then "[]"
      else if many 70 then "[" ^ commas (times (between 1 3) (fn _ => value (depth - 1) t)) ^ "]"
      else "(" ^ value (depth - 1) t ^ " :: " ^ value (depth - 1) ty ^ ")"
  | Ref t => "(Unsynchronized.ref " ^ value (depth - 1) t ^ ")"
  | Tup ts => "(" ^ commas (map (value (depth - 1)) ts) ^ ")"
  | Rec fs => "{" ^ commas (map (fn (l, t) => l ^ " = " ^ value (depth - 1) t) (shuffle fs)) ^ "}"
  | _ =>
      let val cs = constructors ty in
        construct (depth - 1) (if depth > 0 then pick cs else (case ty of Dt _ => hd cs | _ => pick (take 2 cs)))
      end);

(*A pattern, and the variables in it with their types.*)
fun pattern depth ty =
  let
    val r = below 100;
    fun variable () = let val x = fresh "v" in (x, [(x, ty)]) end;
    fun sub t = pattern (depth - 1) t;
    fun subs ts = let val res = map sub ts in (map #1 res, maps #2 res) end;
    fun con (c, NONE) = (c, [])
      | con (c, SOME t) = let val (p, vs) = sub t in ("(" ^ c ^ " " ^ p ^ ")", vs) end;
  in
    if r < 13 then ("_", [])
    else if r < 32 orelse depth <= 0 andalso (case ty of Base _ => false | _ => true) then variable ()
    else if r < 38 andalso depth > 0 then
      let val (p, vs) = sub ty; val (x, v) = variable () in ("(" ^ x ^ " as " ^ p ^ ")", vs @ v) end
    else
      (case ty of
        Base b => (constant b, [])
      | Opt t => if many 35 then ("NONE", []) else con ("SOME", SOME t)
      | List t =>
          (case below 20 of
            n =>
              if n < 5 then ("[]", [])
              else if n < 11 then let val (ps, vs) = subs (times (between 1 3) (K t)) in ("[" ^ commas ps ^ "]", vs) end
              else let val (p, vs) = sub t; val (q, ws) = sub ty in ("(" ^ p ^ " :: " ^ q ^ ")", vs @ ws) end)
      | Ref t => con ("Unsynchronized.ref", SOME t)
      | Tup ts => let val (ps, vs) = subs ts in ("(" ^ commas ps ^ ")", vs) end
      | Rec fs =>
          let
            val fs' = shuffle fs;
            val some = many 30;
            val fs' = if some then tl fs' else fs';
            val (ps, vs) = subs (map #2 fs');
          in ("{" ^ commas (map2 (fn (l, _) => fn p => l ^ " = " ^ p) fs' ps @ (if some then ["..."] else [])) ^ "}", vs) end
      | _ => con (pick (constructors ty)))
  end;

fun shown vs = "[" ^ commas (map (fn (x, t) => show t ^ " " ^ x) (filter (fn _ => many 85) vs)) ^ "]";
fun patterns depth ts = let val res = map (pattern depth) ts in (map #1 res, maps #2 res) end;
fun flexible p = String.isSubstring "..." p;


(* what a program does: each of these answers its tests, functions without argument that give a string *)

fun out n vs = "out " ^ string_of_int n ^ " " ^ shown vs;
fun test s = "fn () => " ^ s;

fun new_datatype i j =
  let
    val name = "t" ^ string_of_int i ^ "_" ^ string_of_int j;
    val n = pick [1, 1, 2, 3, 4, 6];
    fun con c = pick ["C", "D", "A", "Z"] ^ string_of_int i ^ "_" ^ string_of_int j ^ String.str (Char.chr (97 + c));
    val cs =
      if n = 1 then [(con 0, SOME (some_type 2 true))]
      else
        let val _ = datatypes := (name, [("Z", NONE)]) :: ! datatypes  (*it can refer to itself*)
        in map (fn c => (con c, if c = 0 orelse many 30 then NONE else SOME (some_type 2 true))) (0 upto n - 1) end;
    val _ = datatypes := (name, cs) :: filter_out (fn (m, _) => m = name) (! datatypes);
    val _ = put ("datatype " ^ name ^ " = " ^ space_implode " | " (map (fn (c, NONE) => c | (c, SOME t) => c ^ " of " ^ text t) (shuffle cs)) ^ ";");
    (*the function that writes it needs those of its parts, and they may need it*)
    val before_ = ! lines;
    val _ = lines := [];
    val clauses = cs |> map (fn (c, NONE) => "show_" ^ name ^ " " ^ c ^ " = \"" ^ c ^ "\"" | (c, SOME t) => "show_" ^ name ^ " (" ^ c ^ " x) = \"" ^ c ^ " \" ^ " ^ show t ^ " x");
    val others = map (fn s => String.substring (s, 4, size s - 5)) (rev (! lines));
    val _ = lines := before_;
  in put ("fun " ^ space_implode "\n  | " clauses ^ implode (map (fn s => "\nand " ^ s) others) ^ ";") end;

fun many_clauses f =
  let
    val ts = times (pick [1, 1, 1, 2, 2, 3]) (fn _ => some_type 3 true);
    val n = pick [1, 2, 3, 3, 4, 5, 8];
    val clauses = times n (fn c => let val (ps, vs) = patterns (pick [1, 2, 3]) ts in f ^ " " ^ space_implode " " ps ^ " = " ^ out c vs end);
    val rest = if many 60 then [f ^ " " ^ space_implode " " (map (fn _ => if many 50 then fresh "v" else "_") ts) ^ " = \"else\""] else [];
    val rest = if null rest andalso exists flexible clauses then [f ^ " " ^ space_implode " " (map (fn t => "(_: " ^ text t ^ ")") ts) ^ " = \"else\""] else rest;
  in put ("fun " ^ space_implode "\n  | " (clauses @ rest) ^ ";"); times 12 (fn _ => test (f ^ " " ^ space_implode " " (map (value 3) ts))) end;

fun case_of f =
  let
    val ts = times (pick [2, 3]) (fn _ => some_type 2 true);
    val xs = map_index (fn (i, t) => ("x" ^ string_of_int i, t)) ts;
    val clauses = times (pick [2, 3, 4, 6]) (fn c => let val (ps, vs) = patterns 2 ts in "(" ^ commas ps ^ ") => " ^ out c vs end);
  in
    put ("fun " ^ f ^ " (" ^ commas (map (fn (x, t) => x ^ ": " ^ text t) xs) ^ ") = (case (" ^ commas (map (fn (x, _) => if many 50 then x else "I " ^ x) xs) ^ ") of " ^
      space_implode " | " clauses ^ ");");
    times 12 (fn _ => test (f ^ " (" ^ commas (map (value 3) ts) ^ ")"))
  end;

fun function_of_function f =
  let
    val (t, u) = (some_type 2 true, some_type 2 true);
    fun clause _ =
      let val (p, vs) = pattern 2 t; val (q, ws) = pattern 2 u
      in "(" ^ p ^ ": " ^ text t ^ ") => (fn (" ^ q ^ ": " ^ text u ^ ") => " ^ out 1 (vs @ ws) ^ (if many 40 then "" else " | _ => " ^ out 2 vs) ^ ")" end;
    val n = pick [1, 2, 3];
  in
    put ("val " ^ f ^ " = (fn " ^ space_implode " | " (times n clause) ^ ");");
    times 6 (fn _ => test (f ^ " " ^ value 3 t ^ " " ^ value 3 u)) @
    times 6 (fn _ => test ("let val g = " ^ f ^ " " ^ value 3 t ^ " in g " ^ value 3 u ^ " ^ g " ^ value 3 u ^ " end"))
  end;

(*a reference that changes between two applications*)
fun reference f =
  let
    val (p, a, one, two) =
      pick [("(Unsynchronized.ref x)", "r", "1", "5"), ("(Unsynchronized.ref x, _)", "(r, \"b\")", "1", "5"), ("(_, Unsynchronized.ref x)", "(1, r)", "1", "5"),
        ("(a as Unsynchronized.ref x)", "r", "1", "5"), ("({r = Unsynchronized.ref x, ...}: {r: int Unsynchronized.ref, b: int})", "{r = r, b = 1}", "1", "5"),
        ("(Box (Unsynchronized.ref x))", "(Box r)", "1", "5"), ("(SOME (Unsynchronized.ref x))", "(SOME r)", "1", "5"), ("[Unsynchronized.ref x]", "[r]", "1", "5"),
        ("(Unsynchronized.ref (x, _))", "r", "(1, 2)", "(5, 6)"), ("(Unsynchronized.ref (SOME x))", "r", "(SOME 1)", "(SOME 5)")];
    val (before_, between_, more) =
      pick [("val " ^ f ^ " = (fn ", " => fn y => out 0 [string_of_int x, string_of_int y]);", ""), ("fun " ^ f ^ " ", " = (fn y => out 0 [string_of_int x, string_of_int y]);", ""),
        ("fun " ^ f ^ " ", " y = out 0 [string_of_int x, string_of_int y];", ""), ("val " ^ f ^ " = (fn ", " => fn y => fn z => out 0 [string_of_int x, string_of_int (y - z)]);", " 3"),
        ("fun " ^ f ^ " ", " = let val z = x + 1 in fn y => out 0 [string_of_int z, string_of_int y] end;", ""),
        ("val " ^ f ^ " = (fn ", " => let fun h y = out x [string_of_int y] in h end);", ""),
        ("val rec " ^ f ^ " = (fn ", " => fn y => if y < 0 then \"neg\" else out 0 [string_of_int x, string_of_int y]);", "")];
    val r = "let val r = Unsynchronized.ref " ^ one;
  in
    put (before_ ^ p ^ between_);
    [test (r ^ "; val g = " ^ f ^ " " ^ a ^ " in (r := " ^ two ^ "; g 7" ^ more ^ ") end"),
     test (r ^ "; val g = " ^ f ^ " " ^ a ^ "; val s = g 7" ^ more ^ " in (r := " ^ two ^ "; s ^ g 8" ^ more ^ ") end"),
     test (r ^ " in " ^ f ^ " " ^ a ^ " (r := " ^ two ^ "; 9)" ^ more ^ " end")]
  end;

fun binding _ =
  times 6 (fn _ =>
    let
      val (t, u) = (some_type 3 true, some_type 2 true);
      val (p, vs) = pattern 3 t; val (q, ws) = pattern 1 u;
      fun typed (p, t) = "(" ^ p ^ ": " ^ text t ^ ")";
    in
      (case below 3 of
        0 => test ("let val " ^ typed (p, t) ^ " = " ^ value 3 t ^ " in " ^ out 0 vs ^ " end")
      | 1 => test ("let val " ^ typed (p, t) ^ " = (say \"x\"; " ^ value 3 t ^ ") and " ^ typed (q, u) ^ " = (say \"y\"; " ^ value 3 u ^ ") in " ^ out 0 (vs @ ws) ^ " end")
      | _ => test ("(fn " ^ typed (p, t) ^ " => " ^ out 0 vs ^ ") " ^ value 3 t))
    end);

fun exceptions exns f =
  let
    fun clause c = let val (e, t) = pick exns; val (p, vs) = pattern 2 t in e ^ " " ^ p ^ " => " ^ out c vs end;
    val n = pick [1, 2, 4];
  in
    put ("fun " ^ f ^ " g = (g () handle " ^ space_implode " | " (times n clause) ^ ");");
    maps (fn (e, t) => times 6 (fn _ => test (f ^ " (fn () => raise " ^ e ^ " " ^ value 3 t ^ ")"))) exns
  end;

fun equality _ =
  let val t = some_type 3 true in
    times 10 (fn _ =>
      let val a = value 3 t; val b = if many 35 then a else value 3 t in
        if many 60 then test ("Bool.toString (" ^ a ^ " = " ^ b ^ ")")
        else test ("let val x = " ^ a ^ "; val y = " ^ b ^ " in Bool.toString (x = y) ^ Bool.toString (x <> x) ^ Bool.toString (member (op =) [x, x] y) end")
      end)
  end;

fun polymorphic f =
  let val (t, u) = (some_type 2 true, some_type 2 true) in
    put (pick ["fun " ^ f ^ " (x, y) z = if z then (y, x) else (y, x);", "fun " ^ f ^ " p z = (case p of (x, y) => if z then (y, x) else let val (a, b) = p in (b, a) end);",
      "fun " ^ f ^ " (p as (x, _)) z = (#2 p, if z then x else #1 p);"]);
    put ("fun " ^ f ^ "_m g l = (case l of [] => NONE | [x] => SOME (g x) | x :: (y :: _) => if g x = g y then NONE else SOME (g y));");
    put (String.translate (fn #"%" => f | c => String.str c)
      ("datatype 'a q% = Leaf% | Fork% of 'a q% * 'a * 'a q%; fun ins% x Leaf% = Fork% (Leaf%, x, Leaf%) | ins% x (Fork% (l, y, r)) = Fork% (r, y, ins% x l);\n" ^
       "fun list% Leaf% = [] | list% (Fork% (l, x, r)) = list% l @ (x :: list% r);"));
    flat (times 6 (fn _ =>
     [test ("let val (a, b) = " ^ f ^ " (" ^ value 3 t ^ ", " ^ value 3 u ^ ") " ^ pick ["true", "false"] ^ " in " ^ show u ^ " a ^ \" \" ^ " ^ show t ^ " b end"),
      test ("(case " ^ f ^ "_m " ^ show t ^ " [" ^ commas (times (below 4) (fn _ => value 3 t)) ^ "] of NONE => \"none\" | SOME s => s)"),
      test ("space_implode \" / \" (map " ^ show t ^ " (list" ^ f ^ " (fold ins" ^ f ^ " [" ^ commas (times (between 1 5) (fn _ => value 3 t)) ^ "] Leaf" ^ f ^ ")))")]))
  end;

(*A functor that does not know the type of its argument, and two instances of it.*)
fun functor_text name eq_type eq =
  "functor " ^ name ^ " (" ^ (if eq_type then "eqtype" else "type") ^ " t val show: t -> string val a: t val b: t" ^ (if eq then " val eq: t * t -> bool" else "") ^ ") =\n" ^
  "struct\n" ^
  "  datatype d = Z | One of t | Pair of t * t | More of d list * int | Rec of {x: t, y: d option} | T3 of (t * int) * t;\n" ^
  "  exception X of t; exception Y of t * int; exception W;\n" ^
  "  val n = Unsynchronized.ref 0;\n" ^
  "  fun next x = (n := ! n + 1; (! n, x));\n" ^
  "  fun sh Z = \"Z\" | sh (One x) = \"One \" ^ show x | sh (Pair (x, y)) = \"Pair \" ^ show x ^ show y | sh (More (l, k)) = \"More \" ^ commas (map sh l) ^ string_of_int k\n" ^
  "    | sh (Rec {x, y}) = \"Rec \" ^ show x ^ (case y of NONE => \"-\" | SOME d => sh d) | sh (T3 ((x, k), y)) = \"T3 \" ^ show x ^ string_of_int k ^ show y;\n" ^
  "  fun swap (Pair p) = Pair (#2 p, #1 p) | swap (More (l as (_ :: _), 0)) = More (rev l, 1) | swap (d as Rec {y = NONE, ...}) = More ([d], 2)\n" ^
  "    | swap (T3 (x, y)) = Pair (#1 x, y) | swap d = d;\n" ^
  "  val first = One a; val both = Pair (a, b);\n" ^
  "  fun get (One x) = x | get (Pair (_, y)) = y | get (T3 (x, _)) = #1 x | get (More (d :: _, _)) = get d | get (Rec {x, ...}) = x | get _ = raise W;\n" ^
  "  fun try_ f = (f (); \"none\") handle X x => \"X \" ^ show x | Y (x, k) => \"Y \" ^ show x ^ string_of_int k | W => \"W\";\n" ^
  (if eq then "  fun same (One x, One y) = eq (x, y) | same (Pair (x, y), Pair (z, w)) = eq (x, z) andalso eq (y, w) | same (Z, Z) = true | same _ = false;\n" else "") ^
  "  structure In = struct datatype e = E of t | G of d; fun un (E x) = One x | un (G d) = d; val e = E b; end;\n" ^
  "end;\n";

fun functor_ i j =
  let
    val name = string_of_int i ^ "_" ^ string_of_int j;
    val eq_type = many 50; val eq = many 50;
    val _ = functors := functor_text ("F" ^ name) eq_type eq :: ! functors;
    val t = some_type 2 false;
    val _ = show t;
    val (a, b) = (value 3 t, value 3 t);
    val [f, g] = map (fn s => s ^ name) ["I", "J"];
    val _ = [f, g] |> List.app (fn s =>
      put ("structure " ^ s ^ " = F" ^ name ^ "(type t = " ^ text t ^ " val show = " ^ show t ^ " val a = " ^ a ^ " val b = " ^ b ^ (if eq then " val eq = op =" else "") ^ ");"));
    fun v () = value 3 t;
    fun d s =
      (case below 9 of
        0 => s ^ ".One " ^ v () | 1 => s ^ ".Pair (" ^ v () ^ ", " ^ v () ^ ")" | 2 => s ^ ".More ([" ^ s ^ ".One " ^ v () ^ ", " ^ s ^ ".Z], " ^ pick ["0", "1"] ^ ")"
      | 3 => s ^ ".Rec {y = SOME (" ^ s ^ ".One " ^ v () ^ "), x = " ^ v () ^ "}" | 4 => s ^ ".Rec {x = " ^ v () ^ ", y = NONE}" | 5 => s ^ ".T3 ((" ^ v () ^ ", 3), " ^ v () ^ ")"
      | 6 => s ^ ".first" | 7 => s ^ ".both" | _ => s ^ ".Z");
  in
    flat (times 4 (fn _ =>
      let val (p, vs) = pattern 2 t; val (q, ws) = pattern 1 t in
       [test (f ^ ".sh (" ^ f ^ ".swap (" ^ d f ^ "))"), test (show t ^ " (" ^ f ^ ".get (" ^ d f ^ "))"),
        test ("(case " ^ d f ^ " of " ^ f ^ ".One " ^ p ^ " => " ^ out 0 vs ^ " | " ^ f ^ ".Pair (" ^ p ^ ", _) => " ^ out 1 vs ^ " | " ^ f ^ ".T3 ((" ^ p ^ ", 3), _) => " ^ out 2 vs ^
          " | " ^ f ^ ".Rec {y = SOME (" ^ f ^ ".One " ^ q ^ "), ...} => " ^ out 3 ws ^ " | " ^ f ^ ".More (l, 0) => " ^ f ^ ".sh (" ^ f ^ ".More (l, 7)) | _ => \"else\")"),
        test (f ^ ".try_ (fn () => raise " ^ pick [f, g] ^ ".X " ^ v () ^ ")"),
        test ("(raise " ^ pick [f, g] ^ ".Y (" ^ v () ^ ", 1)) handle " ^ f ^ ".Y (" ^ p ^ ", k) => out k " ^ shown vs ^ " | " ^ f ^ ".X " ^ q ^ " => " ^ out 9 ws),
        test (show t ^ " (#2 (" ^ f ^ ".next " ^ v () ^ "))"),
        test (f ^ ".sh (" ^ f ^ ".In.un (" ^ pick [f ^ ".In.E " ^ v (), f ^ ".In.G (" ^ d f ^ ")", f ^ ".In.e"] ^ "))"),
        test ("General.exnMessage (" ^ f ^ "." ^ pick ["X " ^ v (), "Y (" ^ v () ^ ", 4)", "W"] ^ ")")] @
       (if eq then [test ("Bool.toString (" ^ f ^ ".same (" ^ d f ^ ", " ^ d f ^ "))")] else []) @
       (if eq_type then [test ("Bool.toString (" ^ d f ^ " = " ^ d f ^ ")"),
         test ("let val x = " ^ d f ^ " in Bool.toString (x = x) ^ Bool.toString (" ^ f ^ ".In.G x = " ^ f ^ ".In.G " ^ f ^ ".Z) end")] else [])
      end))
  end;


(* programs *)

fun program i =
  let
    val _ = (names := 0; datatypes := []; shows := []; lines := []; functors := []);
    val number = string_of_int i;
    val _ = List.app (new_datatype i) (0 upto pick [1, 2, 3]);
    val exns = [0, 1] |> map (fn j =>
      let val e = "E" ^ number ^ "_" ^ string_of_int j; val t = some_type 2 true
      in put ("exception " ^ e ^ " of " ^ text t ^ ";"); (e, t) end);
    fun some_tests j =
      let val f = "f" ^ number ^ "_" ^ string_of_int j in
        (case below 14 of
          0 => many_clauses f | 1 => many_clauses f | 2 => many_clauses f | 3 => many_clauses f | 4 => case_of f | 5 => binding f | 6 => exceptions exns f
        | 7 => equality f | 8 => equality f | 9 => function_of_function f | 10 => reference f | 11 => functor_ i j | 12 => functor_ i j | _ => polymorphic f)
      end;
    val tests = maps some_tests (0 upto between 9 15);
    fun line (k, t) = "check (\"P" ^ number ^ "." ^ string_of_int k ^ "\", " ^ t ^ ")";
  in
    implode (map (fn s => s ^ "\n") (rev (! functors))) ^ "structure P" ^ number ^ " =\nstruct\nopen Help;\n" ^ space_implode "\n" (rev (! lines)) ^
    "\nfun run () =\n (" ^ space_implode ";\n  " (map_index line tests) ^ ");\nend;\n"
  end;

end;
