(*  Title:      tests/unused.ML

Every expression that can fail or has an effect, in every place that does not need its value: one program for each place. In the text of
a place, @ stands for the expression.
*)

structure Unused_Values =
struct

val expressions =
 [("div", "1 div !zero"), ("mod", "1 mod !zero"), ("quot", "IntInf.quot (1, !zero)"), ("rem", "IntInf.rem (1, !zero)"), ("divc", "1 div 0"),
  ("worddiv", "Word.toInt (Word.div (0w1, !wzero))"), ("wordmod", "Word.toInt (Word.mod (0w1, !wzero))"),
  ("overflow", "FixedInt.toInt (FixedInt.* (Option.valOf FixedInt.maxInt, !two))"),
  ("overflow2", "FixedInt.toInt (FixedInt.~ (Option.valOf FixedInt.minInt))"), ("trunc", "Real.trunc (1.0 / !rzero)"),
  ("floor", "Real.floor (0.0 / !rzero)"), ("sign", "Real.sign (0.0 / !rzero)"), ("hd", "hd (!none)"), ("hdc", "hd []"), ("tl", "length (tl (!none))"),
  ("last", "List.last (!none)"), ("listnth", "List.nth (!none, 3)"), ("nth", "nth (!none) 2"), ("nthneg", "nth [1, 2] (!zero - 1)"),
  ("take", "length (List.take (!none, 2))"), ("drop", "length (List.drop (!none, 2))"), ("splitlast", "#2 (split_last (!none))"),
  ("vecsub", "Vector.sub (!vec, 5)"), ("arrsub", "Array.sub (arr, ~1)"), ("update", "(Array.update (arr, 7, 1); 3)"),
  ("strsub", "Char.ord (String.sub (!str, 9))"), ("substring", "size (String.substring (!str, 2, 99))"),
  ("extract", "size (String.extract (!str, 99, NONE))"), ("array", "Array.length (Array.array (!zero - 1, 0))"),
  ("tabulate", "Vector.length (Vector.tabulate (!zero - 1, fn i => i))"), ("chartab", "size (CharVector.tabulate (!zero - 1, fn _ => #\"a\"))"),
  ("chr", "ord (chr (!zero + 256))"), ("chrneg", "ord (chr (!zero - 1))"), ("succ", "Char.ord (Char.succ Char.maxChar)"),
  ("pred", "Char.ord (Char.pred Char.minChar)"), ("valof", "Option.valOf (!nothing)"), ("the", "the (!nothing)"), ("match", "(case !none of [x] => x)"),
  ("matchfn", "((fn SOME y => y) (!nothing))"), ("matchunused", "(case !none of [_] => 3)"), ("bind", "(let val [x] = !none in x end)"),
  ("bindsome", "(let val SOME y = !nothing in y end)"), ("bindunused", "(let val [_] = !none in 1 end)"),
  ("bindunused2", "(let val [x] = !none in 1 end)"), ("bindsomeunused", "(let val SOME y = !nothing in 2 end)"),
  ("bindnum", "(let val (3, _) = (!zero, 1) in 4 end)"), ("bindstr", "(let val \"x\" = !str in 5 end)"), ("bindtrue", "(let val true = !no in 6 end)"),
  ("bindnested", "(let val (a, SOME (b, _ :: _)) = (1, SOME (2, !none)) in 7 end)"), ("fail", "(raise Fail \"f\")"), ("error", "error \"e\""),
  ("own", "(raise Own (tick \"own\"))"), ("nested", "(raise Fail (error \"inner\"))"), ("tick", "tick \"t\""), ("assign", "(r := !r + 1; !r)"),
  ("inc", "Unsynchronized.inc r"), ("unknown", "(!unknown) 3"), ("deep", "deep (!zero + 3)"), ("check", "check (!zero)"), ("fine", "(!zero + 1)")];

val places =
 [("let_", "let val _ = @ in 1 end"), ("seq", "(@; 2)"), ("letx", "let val x = @ in 3 end"), ("letpair", "let val (x, _) = (@, 1) in 4 end"),
  ("letsnd", "let val (_, y) = (@, 4) in y end"), ("letas", "let val (x as y) = @ in 4 end"), ("letand", "let val x = 4 and y = @ in x end"),
  ("ignore", "(ignore (@); 5)"), ("before", "(6 before ignore (@))"), ("before2", "((6 before (@; ())) + 0)"), ("K", "K 7 (@)"), ("const", "const7 (@)"),
  ("fn", "((fn _ => 7) (@))"), ("fnx", "((fn x => 7) (@))"), ("curried", "second (@) 7"), ("curried2", "(fn _ => fn y => y) (@) 7"),
  ("unknownconst", "(!always7) (@)"), ("sel", "#2 (@, 8)"), ("snd", "snd (@, 8)"), ("fst", "fst (8, @)"), ("record", "#b {a = @, b = 8}"),
  ("order", "#a {b = tick \"first\" + (@), a = tick \"second\"}"), ("orelseyes", "let val _ = !yes orelse (@) > 0 in 9 end"),
  ("orelseno", "let val _ = !no orelse (@) > 0 in 9 end"), ("andalsoyes", "let val _ = !yes andalso (@) > 0 in 9 end"),
  ("andalsono", "let val _ = !no andalso (@) > 0 in 9 end"), ("seqorelse", "(!no orelse (@) > 0; 9)"), ("seqandalso", "(!yes andalso (@) > 0; 9)"),
  ("notorelse", "let val _ = not (!no orelse (@) > 0) in 9 end"), ("iftruefalse", "let val _ = (if (@) > 0 then true else false) in 9 end"),
  ("iffalsetrue", "let val _ = (if (@) > 0 then false else true) in 9 end"), ("orelseseq", "let val _ = !no orelse (@; true) in 9 end"),
  ("firstorelse", "let val _ = (@) > 0 orelse !no in 9 end"), ("firstandalso", "let val _ = (@) > 0 andalso !no in 9 end"),
  ("both", "let val _ = (@) > 5 orelse (@) > 5 in 9 end"), ("letb", "let val b = !no orelse (@) > 0 in 9 end"),
  ("nestedor", "let val _ = !yes andalso ((@) > 5 orelse !no) in 9 end"), ("eqtrue", "let val _ = (!no orelse (@) > 0) = true in 9 end"),
  ("ifor", "(if !no orelse (@) > 0 then 9 else 9)"), ("orelsecall", "let val _ = !no orelse positive (@) in 9 end"),
  ("andalsocall", "let val _ = !yes andalso positive (@) in 9 end"), ("orelseraise", "let val _ = (@) > 5 orelse raise Fail \"orelse\" in 9 end"),
  ("orelseerror", "let val _ = (@) > 5 orelse error \"orelse\" in 9 end"), ("andalsoerror", "let val _ = (@) < 5 andalso error \"andalso\" in 9 end"),
  ("iferror", "let val _ = if (@) > 5 then () else error \"if\" in 9 end"), ("eq", "let val _ = (@) = 3 in 10 end"),
  ("less", "let val _ = (@) < 3 in 10 end"), ("plus", "let val _ = (@) + 1 in 10 end"), ("neg", "let val _ = ~ (@) in 10 end"),
  ("list", "let val _ = [@, 2] in 10 end"), ("pair", "let val _ = (1, @) in 10 end"), ("some", "let val _ = SOME (@) in 10 end"),
  ("recordval", "let val _ = {a = @, b = 1} in 10 end"), ("tostring", "let val _ = string_of_int (@) in 10 end"),
  ("ref", "let val _ = Unsynchronized.ref (@) in 10 end"), ("compare", "let val _ = int_ord (@, 1) in 10 end"),
  ("cat", "let val _ = \"a\" ^ string_of_int (@) in 10 end"), ("max", "let val _ = Int.max (@, 1) in 10 end"), ("case_", "(case @ of _ => 11)"),
  ("casepair", "(case (@, 1) of (_, n) => n + 10)"), ("casesome", "(case SOME (@) of SOME _ => 11 | NONE => 0)"),
  ("casenum", "(case @ of 5 => 11 | _ => 11)"), ("casevar", "(case @ of x => 11)"), ("Kpart", "let val f = K (@) in 12 end"),
  ("fnunit", "let val f = fn () => @ in 12 end"), ("part", "let val f = second (@) in 12 end"), ("seqfn", "let val f = (@; fn x => x + 1) in f 11 end"),
  ("mapfn", "let val f = map (fn _ => @) in 12 end"), ("fun_", "let fun f x = 13 in f (@) end"),
  ("recunused", "let fun f (0, _) = 13 | f (n, x) = f (n - 1, @) in f (!zero + 2, 0) end"),
  ("recunused2", "let fun f 0 _ = 13 | f n x = f (n - 1) (@) in f (!zero + 2) 0 end"),
  ("recbody", "let fun f 0 = 13 | f n = (@; f (n - 1)) in f (!zero + 2) end"),
  ("handle_", "(let val _ = @ in 1 end handle Fail _ => 14 | Div => 15 | Empty => 16)"), ("handleall", "((@; 1) handle _ => 14)"),
  ("handleunit", "((ignore (@) handle Fail _ => ()); 14)"), ("handlelet", "let val _ = (@) handle Fail _ => 1 in 14 end"),
  ("handleor", "(let val _ = !no orelse (@) > 0 in 1 end handle Fail _ => 14 | ERROR _ => 15)"),
  ("handleinner", "((raise Own 1) handle Own _ => (@; 14))"), ("raisearg", "let val _ = (raise Own (@)) handle Own _ => () in 14 end"),
  ("handlenone", "((@; 14) handle Option => 0)"), ("app", "(List.app (fn _ => (@; ())) [1, 2]; 15)"),
  ("map", "let val _ = map (fn _ => @) [1, 2] in 15 end"), ("fold", "fold (fn _ => fn n => (@; n)) [1, 2] 15"),
  ("exists", "let val _ = exists (fn _ => (@) > 5) [1, 2] in 15 end"), ("filter", "let val _ = filter (fn _ => (@) > 5) [1, 2] in 15 end"),
  ("optionmap", "let val _ = Option.map (fn _ => @) (SOME 1) in 15 end"), ("default", "the_default (@) (SOME 16)"),
  ("ifyes", "(if !yes then (@; 17) else 0)"), ("ifno", "(if !no then (@; 0) else 17)"),
  ("ifunit", "let val () = if !yes then ignore (@) else () in 17 end"), ("ifboth", "let val _ = if (@) > 0 then () else () in 17 end"),
  ("setref", "let val r1 = Unsynchronized.ref 0; val _ = r1 := @ in 18 end"),
  ("while_", "let val r1 = Unsynchronized.ref 0; val _ = while (@; !r1 < 2) do r1 := !r1 + 1 in 18 end"),
  ("whilebody", "let val r1 = Unsynchronized.ref 0; val _ = while !r1 < 2 do (r1 := !r1 + 1; ignore (@)) in 18 end"), ("times0", "(20 + 0 * (@))"),
  ("pipeK", "((@) |> K 21)"), ("pipefst", "((21, @) |> fst)"), ("pipesel", "((@, 21) |> #2)"), ("pipepair", "((21, 0) ||> K (@) |> fst)"),
  ("tap", "(21 |> tap (fn _ => ignore (@)))"), ("comp", "((K 21 o (fn _ => @)) 0)"), ("exn", "let exception X of int; val _ = X (@) in 22 end"),
  ("chain", "let val x = @; val y = x + 1; val z = (x, y) in 23 end"), ("ticks", "let val _ = tick \"a\" + (@) + tick \"b\" in 24 end"),
  ("tuple3", "let val _ = (tick \"a\", @, tick \"b\") in 24 end"), ("callargs", "let val _ = three (tick \"a\") (@) (tick \"b\") in 24 end"),
  ("tail", "(tick \"a\"; @)"), ("used", "((@) + 0)")];

(*what the first program declares for all of them*)
val declarations =
  "structure Log =\n" ^
  "struct\n" ^
  "  val no = Unsynchronized.ref false;\n" ^
  "  val r = Unsynchronized.ref 0;\n" ^
  "  val log: string list Unsynchronized.ref = Unsynchronized.ref [];\n" ^
  "  fun tick s = (log := s :: ! log; r := ! r + 1; ! r);\n" ^
  "end;\n" ^
  "\n" ^
  "(*effects of the declarations in a functor*)\n" ^
  "functor Effects (val n: int) =\n" ^
  "struct\n" ^
  "  val _ = ! Log.no orelse Log.tick (\"functor\" ^ string_of_int n) > 0;\n" ^
  "  val x = n;\n" ^
  "end;\n" ^
  "\n" ^
  "structure Values =\n" ^
  "struct\n" ^
  "\n" ^
  "open Help Log;\n" ^
  "exception Own of int;\n" ^
  "\n" ^
  "val zero = Unsynchronized.ref 0;\n" ^
  "val two: FixedInt.int Unsynchronized.ref = Unsynchronized.ref 2;\n" ^
  "val wzero = Unsynchronized.ref 0w0;\n" ^
  "val rzero = Unsynchronized.ref 0.0;\n" ^
  "val none: int list Unsynchronized.ref = Unsynchronized.ref [];\n" ^
  "val nothing: int option Unsynchronized.ref = Unsynchronized.ref NONE;\n" ^
  "val vec = Unsynchronized.ref (Vector.fromList [1, 2, 3]);\n" ^
  "val arr = Array.array (3, 0);\n" ^
  "val str = Unsynchronized.ref \"abc\";\n" ^
  "val yes = Unsynchronized.ref true;\n" ^
  "val unknown: (int -> int) Unsynchronized.ref = Unsynchronized.ref (fn n => raise Fail (\"unknown\" ^ string_of_int n));\n" ^
  "val always7: (int -> int) Unsynchronized.ref = Unsynchronized.ref (fn _ => 7);\n" ^
  "fun deep 0 = raise Fail \"deep\" | deep n = 1 + deep (n - 1);\n" ^
  "fun check n = let val _ = n > 0 orelse error \"check\" in n end;\n" ^
  "fun const7 _ = 7;\n" ^
  "fun second _ y = y;\n" ^
  "fun three a b c = (a: int, b: int, c: int);\n" ^
  "fun positive n = n > 0;\n" ^
  "\n" ^
  "(*effects of declarations*)\n" ^
  "val _ = ! no orelse tick \"orelse\" > 0;\n" ^
  "val _ = ! yes andalso tick \"andalso\" > 0;\n" ^
  "val _ = ! yes orelse tick \"not reached\" > 0;\n" ^
  "val unused_value = tick \"unused value\";\n" ^
  "local val _ = tick \"local\" in val after_local = 1 end;\n" ^
  "structure Effects1 = Effects(val n = 1);\n" ^
  "structure Effects2 = Effects(val n = tick \"argument\");\n" ^
  "val loaded = rev (! log);\n" ^
  "\n" ^
  "fun test_ (name, f) =\n" ^
  "  let\n" ^
  "    val _ = log := [];\n" ^
  "    val _ = r := 0;\n" ^
  "    val res = string_of_int (f ()) handle exn => (case exn of Fail s => \"Fail \" ^ s | ERROR s => \"ERROR \" ^ s | Own n => \"Own \" ^ string_of_int n | _ => General.exnName exn);\n" ^
  "  in ! write (name ^ \": \" ^ res ^ (if null (! log) then \"\" else \" [\" ^ commas (rev (! log)) ^ \"]\") ^ (if ! r = 0 then \"\" else \" r\" ^ string_of_int (! r)) ^ \"\\n\") end;\n" ^
  "\n" ^
  "end;\n";

fun put_in place e =
  let
    fun go (#"(" :: #"@" :: #")" :: cs) = "(" :: e :: ")" :: go cs
      | go (#"@" :: cs) = e :: go cs
      | go (c :: cs) = String.str c :: go cs
      | go [] = [];
  in implode (go (String.explode place)) end;

val number = length places;

fun program i =
  let val (place, text) = nth places i in
    (if i = 0 then declarations else "") ^ "structure P" ^ string_of_int i ^ " =\nstruct\nopen Help Values;\nfun run () =\n (" ^
    (if i = 0 then "! write (\"loaded: \" ^ commas loaded ^ \"\\n\");\n  " else "") ^
    space_implode ";\n  " (map (fn (name, e) => "test_ (\"" ^ place ^ "/" ^ name ^ "\", fn () => " ^ put_in text e ^ ")") expressions) ^ ");\nend;\n"
  end;

end;
