(*  Title:      tests/folds.ML

Random programs that go through trees and lists with functions of several arguments, put together by #>, o, let and fold. The functions
do things at any time: when they get their first argument, the second one, the last one. So it shows if the program goes through a tree
in another order than the source says, or if it does something once that the source does twice. It needs effects.ML, for expressions.
*)

structure Folds =
struct

open Programs;

fun leaf ty = pick (the (AList.lookup (op =) Effects.constants ty));
fun expr env depth ty = Effects.expr env depth ty;
fun tag () = Effects.tag ();
fun ints l : Effects.env = {names = map (pair "int") l, funs = []};
fun cat ss = implode ss;
fun paren s = "(" ^ s ^ ")";


(* functions of two and three arguments *)

(*An expression with these names. Its value stays small, since it can go through many functions like y * y.*)
fun small l depth = cat ["(cut (", expr (ints l) depth "int", "))"];

type names = {twos: string list, threes: string list, walks: string list};

(*What such a function does with x before it gets the next argument, and what it answers then: the text uses the functions that are there.*)
fun two ({twos, ...}: names) =
  let
    val h = Effects.fresh #"h";
    fun int l = small l (between 0 2);
    fun other () = (case twos of [] => "u" | l => pick l ^ " " ^ pick ["x", "1", "(x + 1)"]);
    val text =
      (case below 22 of
        0 => cat [h, " x y = ", int ["x", "y"]]
      | 1 => cat [h, " x y = ", int ["x", "y"], " + y"]
      | 2 => cat [h, " x y = (t ", tag (), " x + y)"]
      | 3 => cat [h, " x = let val c = ", int ["x"], " in fn y => ", int ["x", "c", "y"], " end"]
      | 4 => cat [h, " x = let val p = (x, SOME x) in fn y => #1 p + ", int ["y", "x"], " end"]
      | 5 => cat [h, " x = if x = 1 then I else (fn y => ", int ["x", "y"], ")"]
      | 6 => cat [h, " x = if ", expr (ints ["x"]) 1 "bool", " then I else ", other ()]
      | 7 => cat [h, " 0 = I | ", h, " x = (fn y => ", int ["x", "y"], ")"]
      | 8 => cat [h, " 1 = I | ", h, " 2 = ", (case twos of [] => "u" | l => pick l ^ " 5"), " | ", h, " x = (fn y => x - y)"]
      | 9 => cat [h, " 1 = I | ", h, " 2 = (fn y => t ", tag (), " y)"]
      | 10 => cat [h, " x = (t ", tag (), " (); fn y => ", int ["x", "y"], ")"]
      | 11 => cat [h, " x = let val c = ! r1 in fn y => (r1 := cut (y + x); c + y) end"]
      | 12 => cat [h, " x = (r1 := ! r1 + x; fn y => (r2 := y; y - ! r1))"]
      | 13 => cat [h, " x = let val c = 10 div x in fn y => t ", tag (), " (c + ", int ["y"], ") end"]
      | 14 => cat [h, " x = (if x > 1 then raise B x else fn y => t ", tag (), " (x + y))"]
      | 15 => cat [h, " x = (fn y => if y > 3 then raise B x else x + y)"]
      | 16 => cat [h, " x = ", other ()]
      | 17 => cat [h, " x = ", other (), " #> ", other ()]
      | 18 => cat [h, " x = (let val g = ", other (), " in fn y => g (g y) end)"]
      | 19 => cat [h, " x = (case SOME x of SOME 3 => I | SOME z => (fn y => cut (y * 2 + z)) | NONE => u)"]
      | 20 => cat [h, " x = (let val r = Unsynchronized.ref x in fn y => (r := ! r + y; ! r) end)"]
      | _ => cat [h, " x = (let fun go 0 = I | go n = (fn y => y + n) #> go (n - 1) in go (Int.min (abs x, 3)) end)"]);
  in (h, "fun " ^ text ^ ";\n") end;

fun three ({twos, ...}: names) =
  let
    val h = Effects.fresh #"k";
    fun int l = small l (between 0 2);
    fun two' () = pick (["(fn x => fn y => cut (x * 2 + y))", "(K u)", "(K I)"] @ twos);
    val text =
      (case below 12 of
        0 => cat [h, " x z y = ", int ["x", "y", "z"], " + y"]
      | 1 => cat [h, " x z y = ", int ["x", "y", "z"]]
      | 2 => cat [h, " x = (t ", tag (), " (); fn z => fn y => ", int ["x", "z", "y"], ")"]
      | 3 => cat [h, " x z = let val c = ", int ["x", "z"], " in fn y => ", int ["x", "c", "z", "y"], " end"]
      | 4 => cat [h, " x z = if x = z then I else ", two' (), " z"]
      | 5 => cat [h, " x = ", two' ()]
      | 6 => cat [h, " x z = ", two' (), " x #> ", two' (), " z"]
      | 7 => cat [h, " 0 z = ", two' (), " z | ", h, " x 1 = ", two' (), " x | ", h, " x z = (fn y => ", int ["x", "y", "z"], ")"]
      | 8 => cat [h, " 1 z = ", two' (), " z | ", h, " x 1 = ", two' (), " x"]
      | 9 => cat [h, " x = let val c = ! r1 in fn z => fn y => (r1 := z; c + y) end"]
      | 10 => cat [h, " x = (if x = 2 then raise A else ", two' (), ")"]
      | _ => cat [h, " x z = K (", int ["x", "z"], ")"]);
  in (h, "fun " ^ text ^ ";\n") end;


(* functions that go through a tree *)

(*An expression of type int -> int. f: the function that the walk has got, w: the walk itself with it, ts: trees, n: a number, test: a test.*)
fun composed depth ({twos, threes, walks}: names) (f, w, ts, n, test) =
  let
    fun sub () = composed (depth - 1) {twos = twos, threes = threes, walks = walks} (f, w, ts, n, test);
    fun walk () = (case ts of [] => f n | _ => w (pick ts));
  in
    if depth <= 0 then
      (case below 12 of
        0 => "I" | 1 => paren (f n) | 2 => paren (f (paren (n ^ " + 1"))) | 3 => paren (f "2")
      | 4 => (case twos of [] => "u" | l => paren (pick l ^ " " ^ n))
      | 5 => "(fn y => y + " ^ n ^ ")"
      | 6 => (case walks of [] => paren (walk ()) | l => (case ts of [] => "I" | _ => paren (pick l ^ " " ^ pick (twos @ ["(K I)", "add2"]) ^ " " ^ pick ts)))
      | _ => paren (walk ()))
    else
      (case below 20 of
        0 => paren (sub () ^ " o " ^ sub ())
      | 1 => cat ["(let val g = ", sub (), "; val h = ", sub (), " in fn y => h (g y) end)"]
      | 2 => cat ["(let val g = ", sub (), "; val h = ", sub (), " in fn y => g (h y) end)"]
      | 3 => cat ["(let val g = ", sub (), " in fn y => g (", sub (), " y) end)"]
      | 4 => cat ["(let val g = ", sub (), " in g #> ", sub (), " end)"]
      | 5 => cat ["(let val g = ", sub (), " in g #> g end)"]
      | 6 => cat ["(if ", test (), " then ", sub (), " else ", sub (), ")"]
      | 7 => cat ["(case ", n, " of 0 => ", sub (), " | 1 => ", sub (), " | _ => ", sub (), ")"]
      | 8 => cat ["(fn y => ", sub (), " (", sub (), " y))"]
      | 9 => cat ["(fold (fn x => ", f "x", ") [", n, ", 1, ", n, "])"]
      | 10 => cat ["(fold_rev (fn x => ", f "x", ") [", n, ", 3])"]
      | 11 => cat ["(t ", tag (), " (); ", sub (), ")"]
      | 12 => cat ["(#1 (", sub (), ", ", sub (), "))"]
      | _ => paren (space_implode " #> " (times (between 2 4) (fn _ => sub ()))))
  end;

(*The arguments of a walk: the function and the tree, in any order, or another function first.*)
fun walk (names: names) =
  let
    val w = Effects.fresh #"w";
    val kind = below 12;
    val is_three = kind >= 6 andalso kind <= 7;
    fun head t =
      (case kind of
        8 => cat [w, " ", t, " f"]
      | 9 => cat [w, " (f, e) ", t]
      | 5 => cat [w, " e f ", t]
      | 10 => cat [w, " p f ", t]
      | 11 => cat [w, " f p ", t]
      | _ => cat [w, " f ", t]);
    fun call t =
      (case kind of
        8 => cat [w, " ", t, " f"]
      | 9 => cat [w, " (f, ", pick ["e", "e", "u"], ") ", t]
      | 5 => cat [w, " ", pick ["e", "e", "e", "u"], " f ", t]
      | 10 => cat [w, " p f ", t]
      | 11 => cat [w, " f p ", t]
      | _ => cat [w, " ", if chance 92 then "f" else if is_three then "(K f)" |> K "f" else pick (["(fn x => f (x + 1))", "(fn x => fn y => f x (y + 1))"] @ #twos names), " ", t]);
    fun f x = if is_three then cat ["f ", x, " ", pick [x, "1", "2"]] else if (kind = 5 orelse kind = 9) andalso chance 25 then "(K e) " ^ x else "f " ^ x;
    fun test () = if kind >= 10 andalso chance 80 then "p n" else if chance 15 then cat ["t ", tag (), " n > ", string_of_int (below 3)] else "n > " ^ string_of_int (below 3);
    fun body ts n = composed (pick [0, 1, 1, 1, 2]) names (f, call, ts, n, test);
    val node = cat [paren (call "a"), " #> ", paren (f "n"), " #> ", paren (call "b")];
    val node = if kind >= 10 andalso chance 70 then cat ["(if p n then ", node, " else ", paren (call "a"), " #> ", paren (call "b"), ")"] else node;
    val clauses =
      [head "(Node (a, n, b))" ^ " = " ^ (if chance 30 then node else body ["a", "b"] "n"),
       head "(Num n)" ^ " = " ^ body [] "n"] @
      (if chance 85 then [head "Leaf" ^ " = " ^ pick ["I", "I", "I", "(fn y => y + 1)", "f 0" |> (fn s => if is_three then "f 0 0" else s)]] else []);
    val head_text = if kind = 5 orelse kind = 9 then "e: int -> int" else "";
    val text = "fun " ^ space_implode "\n  | " (if chance 50 then clauses else rev clauses) ^ ";\n";
    fun predicate () = pick ["(fn x => x > 1)", cat ["(fn x => t ", tag (), " (x > 1))"], "(fn x => (r1 := cut (! r1 + 1); x > ! r1))", "(fn x => if x = 2 then raise A else x < 3)", "(K true)",
      "(fn x => (u x; false))"];
    (*how it is called: with a function, a tree*)
    fun use g t =
      (case kind of
        8 => cat [w, " ", t, " ", g]
      | 9 => cat [w, " (", g, ", ", pick ["u", "I", "(fn y => cut (y * 2))"], ") ", t]
      | 5 => cat [w, " ", pick ["u", "I", "(fn y => cut (y * 2))", "(fn y => if y = 2 then raise A else y)"], " ", g, " ", t]
      | 10 => cat [w, " ", predicate (), " ", g, " ", t]
      | 11 => cat [w, " ", g, " ", predicate (), " ", t]
      | _ => cat [w, " ", g, " ", t]);
  in {name = w, text = text, is_three = is_three, simple = kind < 5, use = use, head = head_text} end;


(* programs *)

fun program i =
  let
    val _ = (Effects.tags := 0; Effects.names := 0);
    val number = string_of_int i;
    fun more 0 _ names = ("", names)
      | more n make names = let val (a, names) = make names; val (b, names) = more (n - 1) make names in (a ^ b, names) end;
    val none: names = {twos = [], threes = [], walks = []};
    val (twos, names) = more (between 4 8) (fn ns as {twos, threes, walks} => let val (h, s) = two ns in (s, {twos = h :: twos, threes = threes, walks = walks}) end) none;
    val (threes, names) = more (between 2 4) (fn ns as {twos, threes, walks} => let val (h, s) = three ns in (s, {twos = twos, threes = h :: threes, walks = walks}) end) names;
    val all = Unsynchronized.ref [];
    val (walks, names) =
      more (between 3 6) (fn ns as {twos, threes, walks} =>
        let val w = walk ns
        in all := w :: ! all; (#text w, {twos = twos, threes = threes, walks = if #simple w then #name w :: walks else walks}) end) names;
    val env: Effects.env = {names = [("int", "(! r1)")], funs = []};
    fun function is_three =
      if is_three then
        (case below 4 of
          0 => paren ("fn x => " ^ pick (#twos names))
        | 1 => cat ["(fn x => fn z => fn y => ", small ["x", "z", "y"] 1, ")"]
        | _ => pick (#threes names))
      else
        (case below 9 of
          0 => cat ["(fn x => let val h = ", expr env 2 "fn2", " x in fn y => cut (h y) end)"]
        | 1 => cat ["(fn x => fn y => ", small ["x", "y"] 1, " + y)"]
        | 2 => paren (pick (#threes names) ^ " " ^ expr env 1 "int")
        | _ => pick (#twos names));
    fun some_tree depth =
      if depth = 0 orelse chance 10 then (if chance 75 then "Num " ^ string_of_int (below 5) else "Leaf")
      else cat ["Node (", some_tree (depth - 1), ", ", string_of_int (below 5), ", ", some_tree (depth - 1), ")"];
    fun tree () = paren (if chance 15 then expr env (between 1 3) "tree" else some_tree (between 1 3));
    fun test j =
      let
        val w = pick (! all);
        fun call () = #use w (function (#is_three w)) (tree ());
        val start = if chance 75 then string_of_int (below 9) else expr env 1 "int";
        val text =
          (case below 16 of
            0 => cat ["(fold (fn tr => ", #use w (function (#is_three w)) "tr", ") [", tree (), ", ", tree (), "] (", start, "))"]
          | 1 => cat ["((", call (), " #> ", call (), ") (", start, "))"]
          | 2 => cat ["(let val g = ", call (), " in g (", start, ") + g 1 end)"]
          | 3 => cat ["(let val g = ", call (), "; val _ = ", expr env 1 "unit", " in g (", start, ") end)"]
          | 4 => cat ["(fold (", function false, ") ", expr env 2 "il", " (", start, "))"]
          | 5 => cat ["(", start, " |> ", call (), " |> ", call (), ")"]
          | 6 => cat ["(fold (", function false, ") [1, 2] ", expr env 1 "int", " |> ", call (), ")"]
          | _ => cat [call (), " (", start, ")"]);
      in "  test (reset_state, after, text) (\"P" ^ number ^ "." ^ string_of_int j ^ "\", fn () => string_of_int (" ^ text ^ "));\n" end;
    val tests = implode (times (between 15 25) test);
  in
    "structure P" ^ number ^ " =\nstruct\nopen Help;\nval _ = reset ();\n" ^ Effects.state ^
    "structure F1 = struct exception A; exception B of int end; structure F2 = struct exception A; exception B of int end;\n" ^
    "fun cut n = if Int.abs n < 1000000000000 then n else n mod 1000003;\n" ^ twos ^ threes ^ walks ^
    "val loaded = snapshot ();\n" ^
    "fun reset_state () = (r1 := 1; r2 := 0; rs := \"s\"; rl := [2, 1]; Array.modifyi (fn (i, _) => i) arr);\n" ^
    "fun after () = \" \" ^ string_of_int (! r1) ^ \" \" ^ string_of_int (! r2) ^ \" \" ^ String.toString (! rs) ^ \" \" ^ show_il (! rl) ^ \" \" ^ show_il (Array.foldr (op ::) [] arr);\n" ^
    "fun text A = SOME \"A\" | text (B n) = SOME (\"B \" ^ string_of_int n) | text (C (n, s)) = SOME (\"C \" ^ string_of_int n ^ String.toString s) | text _ = NONE;\n" ^
    "fun run () =\n (start \"P" ^ number ^ "\" loaded;\n" ^ tests ^ "  ());\nend;\n"
  end;

end;
