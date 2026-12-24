(*  Title:      tests/effects.ML

Random programs in which every place of an expression can print, change or raise something: a wrong order of evaluation, a lost
evaluation and one too many show at once.

The forms of expressions are templates. Between two % stands what goes there:

  %int%       an expression of this type; %*% one of the type that is wanted; with - after the type it is a smaller one
  %*+x:int%   the same, and it can use $x, a name for an int; +!x:int stands for (! $x)
  %.int%      a constant or a name of this type
  %?a|b%      one of these texts
  %#%         a new number for the log
  %@%         a call of one of the functions of the program

  $x          a new name, the same one for the same letter within a template
*)

structure Effects =
struct

open Programs;

(* forms *)

(*for every type*)
val general =
 ["(if %bool% then %*% else %*%)", "(if %bool% then %*% else %*%)",
  "(let val $x = %int% in %*+x:int% end)", "(let val $x = %int% in %*+x:int% end)", "(let val $x = %il% in %*+x:il% end)", "(let val $x = %string% in %*+x:string% end)",
  "(let val $x = %int% in %*+x:int% end)", "(let val $x = %bool% in %*+x:bool% end)", "(let val $x = %string% in %*+x:string% end)",
  "(let val $x = %il% in %*+x:il% end)", "(let val $x = %io% in %*+x:io% end)", "(let val $x = %pair% in %*+x:pair% end)",
  "(let val $x = %real% in %*+x:real% end)", "(let val $x = %word% in %*+x:word% end)", "(let val $x = %tree% in %*+x:tree% end)",
  "(let val $x: int -> int = %fn% in %*+x:fn% end)", "(let val $x: int -> int -> int = %fn2% in %*+x:fn2% end)",
  "(let val $x: int -> int -> int = %fn2% in %*+x:fn2% end)", "(let val $x = %unit% in %*+x:unit% end)",
  "(let val _ = %int% in %*% end)", "(let val _ = %string% in %*% end)", "(let val _ = %il% in %*% end)", "(let val _ = %real% in %*% end)",
  "(let val _ = %unit% in %*% end)", "(let val _ = %bool% in %*% end)", "(let val _ = %fn2% in %*% end)", "(let val () = %unit% in %*% end)",
  "(let val $x = %int-%; val _ = %unit-%; val $y = %il-+x:int% in %*+x:int+y:il% end)",
  "(let val _ = %int-%; val $x = %string-%; val _ = %il-+x:string%; val $y = %bool-% in %*+x:string+y:bool% end)",
  "(let val $x = %int% and $y = %int% in %*+x:int+y:int% end)", "(let val [$x] = %il% and $y = %int% in %*+x:int+y:int% end)",
  "(let val [$x] = %il% in %*+x:int% end)", "(let val $x :: _ = %il% in %*+x:int% end)", "(let val _ :: _ = %il% in %*% end)",
  "(let val [] = %il% in %*% end)", "(let val [_, $x] = %il% in %*+x:int% end)", "(let val $x :: $y :: _ = %il% in %*+x:int+y:int% end)",
  "(let val SOME $x = %io% in %*+x:int% end)", "(let val SOME _ = %io% in %*% end)", "(let val NONE = %io% in %*% end)",
  "(let val ($x, $y) = %pair% in %*+x:int+y:int% end)", "(let val (_, $x) = %pair% in %*+x:int% end)", "(let val (1, $x) = %pair% in %*+x:int% end)",
  "(let val ($x, 2) = %pair% in %*+x:int% end)", "(let val 1 = %int% in %*% end)", "(let val Num $x = %tree% in %*+x:int% end)",
  "(let val Node (_, $x, _) = %tree% in %*+x:int% end)", "(let val Node (Num $x, $y, _) = %tree% in %*+x:int+y:int% end)",
  "(let val true = %bool% in %*% end)", "(let val \"a\" = %string% in %*% end)",
  "(case %io% of NONE => %*% | SOME $x => %*+x:int%)", "(case %io% of SOME $x => %*+x:int% | NONE => %*%)", "(case %io% of SOME $x => %*+x:int%)",
  "(case %il% of [] => %*% | $x :: $y => %*+x:int+y:il%)", "(case %il% of $x :: $y => %*+x:int+y:il% | [] => %*%)",
  "(case %il% of [$x] => %*+x:int% | _ => %*%)", "(case %il% of $x :: $y => %*+x:int+y:il%)", "(case %il% of ($l as $x :: _) => %*+l:il+x:int% | $l => %*%)",
  "(case %tree% of Num $x => %*+x:int% | _ => %*%)", "(case %tree% of Node (Num _, $x, _) => %*+x:int% | Leaf => %.*% | _ => %*%)",
  "(case %tree% of Leaf => %*% | Num $x => %*+x:int%)",
  "(case (%int%, %io%) of (0, SOME $x) => %*+x:int% | ($x, NONE) => %*+x:int% | _ => %*%)",
  "(case %int% of 0 => %*% | 1 => %*% | %?~1|2|1073741824|18446744073709551616% => %*% | _ => %*%)",
  "(case %string% of \"\" => %*% | \"a\" => %*% | \"abc\" => %*% | _ => %*%)", "(case %string% of \"\" => %*% | \"a\" => %*% | \"abc\" => %*%)",
  "(case %word% of 0w0 => %*% | 0w1 => %*% | 0wx7FFFFFFF => %*% | _ => %*%)",
  "(case %char% of #\"a\" => %*% | #\"\\000\" => %*% | #\"\\255\" => %*% | _ => %*%)",
  "(%*% handle A => %*% | B $x => %*+x:int%)", "(%*% handle B $x => %*+x:int%)", "(%*% handle Fail _ => %*% | Div => %.*%)",
  "(%*% handle Empty => %*% | Subscript => %.*%)", "(%*% handle C ($x, _) => %*+x:int% | A => %*%)", "(%*% handle C (0, $s) => %*+s:string% | C ($x, \"a\") => %*+x:int%)",
  "(%*% handle ERROR _ => %*% | Bind => %.*% | Match => %.*%)", "(%*% handle Option => %*% | Overflow => %.*% | Size => %.*% | Chr => %.*%)",
  "((%*% handle Div => raise B %int%) handle B _ => %*%)",
  "(%*% handle Subscript => %*%)", "(%*% handle Subscript => %*% | Bind => %*% | ListPair.UnequalLengths => %*%)", "(%*% handle Bind => %*%)",
  "(%*% handle Match => %*% | Subscript => %*% | exn => (t %#% (); Exn.reraise exn))", "(%*% handle _ => %*%)",
  "(%unit-%; %*%)", "(%int-%; %*%)", "(%string-%; %unit-%; %*%)", "(%il-%; %bool-%; %*%)", "(%real-%; %*%)", "(%word-%; %io-%; %*%)", "(%tree-%; %pair-%; %*%)",
  "(if %bool% then %*% else raise A)", "(if %bool% then %*% else raise B (%int-%))", "(if %bool% then %*% else raise C (%int-%, %string-%))",
  "(if %bool% then %*% else raise Fail (%string-%))", "(if %bool% then %*% else raise %?Div|Subscript|ERROR \"e\"%)",
  "%@%", "%@%", "%@%",
  "(let fun $f $x $y = %*+x:int+y:int% in $f (%int%) (%int%) end)",
  "(let fun $f 0 $y = %*+y:int% | $f $x $y = (%int-+x:int+y:int%; $f ($x - 1) (u ($y))) in $f 2 (%int%) end)",
  "(let exception $X of int in (if %bool% then raise $X (%int%) else %*%) handle $X $z => %*+z:int% end)",
  "(%*% before %unit%)", "(%*% before %unit%)",
  "(#2 (%int%, %*%))", "(#1 (%*%, %string%))", "(#b {c = %int%, b = %*%, a = %bool%})", "(fst (%*%, %int%))", "(snd (%int%, %*%))", "(K (%*%) (%int%))", "(I (%*%))",
  "(let val $r = Unsynchronized.ref 0; val _ = while (%unit-%; ! $r < 2) do ($r := ! $r + 1; %unit-%) in %*% end)",
  "((fn $x => %*+x:int%) (%int%))", "((fn _ => %*%) (%int%))", "((fn ($x, _) => %*+x:int%) (%int%, %string%))",
  "(r1 := %int-%; %*%)", "(r2 := %int-%; %*%)", "(rs := %string-%; %*%)", "(rl := %il-%; %*%)", "(Array.update (arr, %?0|1|2%, %int-%); %*%)", "(Array.update (arr, %int-%, %int-%); %*%)",
  "(let val $r = Unsynchronized.ref (%int%) in %*+!r:int% end)", "(let val $r = Unsynchronized.ref (%int%) in ($r := %int-+!r:int%; %*+!r:int%) end)",
  "(let fun $f $a = let val $c = %int-+a:int% in fn $b => %*+a:int+b:int+c:int% end; val $g = $f (%int%) in ($g 1; $g (%int-%)) end)",
  "(let fun $f $a = let val $c = %int-+a:int% in fn $b => %*+a:int+b:int+c:int% end; val $g = $f (%int%) in $g (%int-%) end)",
  "(let fun $f $a = let val $c = %int-+a:int% in fn $b => %*+a:int+b:int+c:int% end in $f (%int-%) (%int-%) end)",
  "(let fun $f 0 $a = %*+a:int% | $f $n $a = $g ($n - 1) (%int-+a:int%) and $g 0 _ = %*-% | $g $n $a = (%unit-+a:int%; $f ($n - 1) $a) in $f %?0|1|2|3% (%int%) end)",
  "(let fun $f $x $y = (t %#% (); if $y then $x else $x) in (ignore ($f (%string%) (%bool-%)); $f (%*%) (%bool-%)) end)",
  "(let val {a = $x, ...} = {b = %string%, a = %int%, c = %io%} in %*+x:int% end)", "(let val {c = SOME _, a = $x, ...} = {c = %io%, b = %bool%, a = %int%} in %*+x:int% end)",
  "(let val $x = %il%; val $x = %int%; val $x = $x + 1 in %*+x:int% end)", "(let val $x = %string%; val $x = size $x in %*+x:int% end)",
  "((if %bool% then raise F1.B (%int%) else %*%) handle F2.B _ => %*% | F1.B _ => %*%)", "((if %bool% then raise F1.B (%int%) else %*%) handle F2.B _ => %*% | F2.A => %*%)",
  "(let val rec $f = fn $n => if $n <= 0 then 0 else %int-+n:int% + $f ($n - 1); val _ = $f (%int-% mod 4) in %*% end)",
  "(Future.join (Future.fork (fn () => %*%)))", "(let val $p = Future.promise (fn () => ()) in Future.fulfill $p (%*%); Future.join $p end)",
  "(Future.join (Future.map (fn _ => %*%) (Future.value 1)))", "(Timeout.apply (Time.fromSeconds 60) (fn () => %*%) ())",
  "(Exn.release (Exn.capture (fn () => %*%) ()))", "(Exn.release (Exn.result (fn () => %*%) ()))", "(Thread_Attributes.uninterruptible (fn _ => fn () => %*%) ())",
  "(Unsynchronized.setmp r1 (%int%) (fn () => %*%) ())", "(let val _ = Synchronized.change_result sv (fn $x => (t %#% ($x + ! r1), $x + 1)) in %*% end)",
  "(Lazy.force (Lazy.value (%*%)))", "(let val $z = Lazy.lazy (fn () => %*%) in (Lazy.force $z; Lazy.force $z) end)",
  "(the_default (%*%) (if %bool% then SOME (%*%) else NONE))"];

val own =
 [("int",
   ["(%int% + %int%)", "(%int% - %int%)", "(%int% * %int%)", "(%int% div %int%)", "(%int% mod %int%)", "(~ (%int%))", "(abs (%int%))",
    "(IntInf.quot (%int%, %int%))", "(IntInf.rem (%int%, %int%))", "(Int.min (%int%, %int%))", "(Int.max (%int%, %int%))",
    "(IntInf.andb (small (%int%), small (%int%)))", "(IntInf.orb (small (%int%), small (%int%)))", "(IntInf.xorb (small (%int%), small (%int%)))",
    "(IntInf.notb (%int%))", "(IntInf.<< (%int%, %?0w0|0w1|0w31|0w40|0w3%))", "(IntInf.~>> (%int%, %?0w0|0w1|0w31|0w40|0w3%))", "(IntInf.pow (%int%, %?0|1|2|5|~1%))",
    "(size (%string%))", "(length (%il%))", "(hd (%il%))", "(List.last (%il%))", "(nth (%il%) (%int%))", "(the (%io%))", "(the_default (%int%) (%io%))",
    "(#1 (%pair%))", "(#2 (%pair%))", "(! r1)", "(! r2)", "(Unsynchronized.inc r1)", "(Unsynchronized.dec r2)", "(! r1 + (r1 := %int%; ! r1))",
    "(Array.sub (arr, 1) + (Array.update (arr, 1, %int%); Array.sub (arr, 1)))", "(three (! r1) (r1 := %int%; ! r2) (r2 := ! r1; ! r2))",
    "(Array.sub (arr, %int%))", "(Vector.sub (%vec%, %int%))", "(Vector.length (%vec%))", "(Array.length arr)",
    "(Array.foldl (fn ($a, $b) => $a + %int-+a:int% * $b) (%int%) arr)", "(Vector.foldr (fn ($a, $b) => %int-+b:int% - $b + $a) (%int%) (%vec%))",
    "(Word.toInt (%word%))", "(Word.toIntX (%word%))", "(Char.ord (%char%))", "(Real.floor (%real%))", "(Real.ceil (%real%))", "(Real.trunc (%real%))",
    "(Real.round (%real%))", "(Real.sign (%real%))", "(fold (fn $x => fn $y => $x + 2 * $y) (%il%) (%int%))", "(fold_rev (fn $x => fn $y => $x - $y) (%il%) (%int%))",
    "(List.foldl (fn ($x, $y) => %int-+x:int% + $y) (%int%) (%il%))", "((%fn%) (%int%))", "((%fn2%) (%int%) (%int%))", "((%fn2%) (%int%) (%int%))",
    "(let val $f = %fn2% in $f (%int%) (%int%) + $f 1 (%int-%) end)", "(fold_rev (%fn2%) (%il%) (%int%))", "(fold (%fn2%) (%il%) (%int%))",
    "(%int% |> (%fn2%) (%int%))", "(%pair% |-> (%fn2%))", "(uncurry (%fn2%) (%pair%))", "(apply2 (%fn%) (%pair%) |> (op +))", "((%fn% #> %fn%) (%int%))",
    "(((%fn2%) (%int%) o (%fn%)) (%int%))", "(total (%tree%))", "(#a {b = %int%, a = %int%})", "(the_default 0 (Int.fromString (%string%)))",
    "(Substring.size (Substring.dropl Char.isSpace (Substring.full (%string%))))",
    "(Inttab.fold (fn ($k, $v) => fn $n => $k + $v + 2 * $n) (fold (fn $x => Inttab.update ($x, %int-+x:int%)) (%il%) Inttab.empty) (%int%))",
    "(Word8Vector.length (Byte.stringToBytes (%string%)))", "(length (%il% ~~ %il%))", "(Symtab.size (fold (fn $x => Symtab.update_new ($x, ())) (%sl%) Symtab.empty))",
    "(Integer.sum (%il%))", "(Word8.toIntX (Word8.fromInt (%int%)))", "(IntInf.log2 (%int%))", "(Integer.gcd (%int%) (%int%))",
    "(let val $f = %fn% in $f (%int%) + $f 1 end)", "(Lazy.force (Lazy.lazy (fn () => %int%)))", "(let val $z = Lazy.lazy (fn () => %int%) in Lazy.force $z + Lazy.force $z end)",
    "(FixedInt.toInt (FixedInt.+ (FixedInt.fromInt (%int%), 1)))", "(FixedInt.toInt (FixedInt.* (FixedInt.fromInt (%int%), FixedInt.fromInt (%int%))))"]),
  ("bool",
   ["(%int% < %int%)", "(%int% <= %int%)", "(%int% = %int%)", "(%int% <> %int%)", "(%bool% orelse %bool%)", "(%bool% andalso %bool%)", "(not (%bool%))", "(%bool% = %bool%)",
    "(%string% = %string%)", "(String.< (%string%, %string%))", "(%il% = %il%)", "(%io% = %io%)", "(%tree% = %tree%)", "(%pair% = %pair%)", "(null (%il%))",
    "(is_some (%io%))", "(is_none (%io%))", "(Real.< (%real%, %real%))", "(Real.== (%real%, %real%))", "(Real.isNan (%real%))", "(Real.signBit (%real%))",
    "(Word.< (%word%, %word%))", "(%word% = %word%)", "(exists (fn $x => $x > %int-+x:int%) (%il%))", "(forall (fn $x => $x < %int-+x:int%) (%il%))",
    "(member (op =) (%il%) (%int%))", "(String.isPrefix (%string%) (%string%))", "(String.isSubstring (%string%) (%string%))", "(Char.isAlpha (%char%))",
    "(pointer_eq (r1, r1))", "(r1 = r2)", "(eq_list (op =) (%il%, %il%))"]),
  ("string",
   ["(%string% ^ %string%)", "(string_of_int (%int%))", "(Int.toString (%int%))", "(String.substring (%string%, %int%, %int%))", "(String.str (String.sub (%string%, %int%)))",
    "(String.extract (%string%, %int%, NONE))", "(String.concat [%string%, %string%])", "(String.map (fn $c => %char-+c:char%) (%string%))",
    "(String.translate (fn $c => %string-+c:char%) (%string%))", "(commas (%sl%))", "(space_implode (%string%) (%sl%))", "(Real.toString (%real%))",
    "(Real.fmt (StringCvt.FIX (SOME %?0|1|3|~1%)) %?1.5|0.05|(~2.5)|123.456%)", "(Bool.toString (%bool%))", "(! rs)",
    "(Substring.string (Substring.slice (Substring.full (%string%), %int%, SOME (%int%))))", "(#1 (Substring.base (Substring.triml %?0|2|(~1)% (Substring.full (%string%)))))",
    "(Byte.bytesToString (Word8Vector.fromList [Word8.fromInt (%int%), 0w65]))", "(Substring.concat (map Substring.full (%sl%)))", "(Position.here Position.none ^ %string%)",
    "(quote (%string%))", "(Word.toString (%word%))", "(String.toString (%string%))", "(String.str (%char%))", "(StringCvt.padLeft #\".\" %?0|3|6|(~1)% (%string%))",
    "(CharVector.tabulate (%?0|3|~1|2%, fn $i => Char.chr (97 + $i)))", "(Int.fmt StringCvt.HEX (%int%))", "(unprefix (%string%) (%string%))",
    "(the_default \"none\" (try (unsuffix (%string%)) (%string%)))"]),
  ("real",
   ["(%real% + %real%)", "(%real% - %real%)", "(%real% * %real%)", "(%real% / %real%)", "(Real.fromInt (%int%))", "(~ (%real%) : real)", "(Real.abs (%real%))",
    "(Real.max (%real%, %real%))", "(Real.min (%real%, %real%))", "(Math.sqrt (%real%))", "(Real.realFloor (%real%))", "(Real.copySign (%real%, %real%))", "(Real.checkFloat (%real%))"]),
  ("word",
   ["(Word.+ (%word%, %word%))", "(Word.- (%word%, %word%))", "(Word.* (%word%, %word%))", "(Word.div (%word%, %word%))", "(Word.mod (%word%, %word%))",
    "(Word.<< (%word%, %word%))", "(Word.>> (%word%, %word%))", "(Word.~>> (%word%, %word%))", "(Word.andb (%word%, %word%))", "(Word.orb (%word%, %word%))",
    "(Word.xorb (%word%, %word%))", "(Word.notb (%word%))", "(Word.fromInt (%int%))", "(Word.fromLargeWord (Word8.toLarge (Word8.fromInt (%int%))))", "(Word.~ (%word%))"]),
  ("char", ["(Char.chr (%int%))", "(Char.succ (%char%))", "(Char.pred (%char%))", "(String.sub (%string%, %int%))", "(Char.toUpper (%char%))"]),
  ("il",
   ["(%int% :: %il%)", "(%il% @ %il%)", "[%int%, %int%, %int%]", "(tl (%il%))", "(rev (%il%))", "(map (%fn%) (%il%))", "(map ((%fn2%) (%int%)) (%il%))",
    "(map2 (%fn2%) (%il%) (%il%))", "(#1 (fold_map (fn $x => fn $y => ($x + $y, (%fn-%) $y)) (%il%) (%int%)))", "(fold cons (%il%) (%il%))",
    "(map (fn $x => %int-+x:int% + $x) (%il%))", "(filter (fn $x => $x > %int-+x:int%) (%il%))", "(List.take (%il%, %int%))", "(List.drop (%il%, %int%))",
    "(sort int_ord (%il%))", "(! rl)", "(maps (fn $x => [$x, %int-+x:int%]) (%il%))", "(map_filter (fn $x => if $x > 1 then SOME (%int-+x:int%) else NONE) (%il%))",
    "(distinct (op =) (%il%))", "(List.tabulate (%?0|3|~1%, fn $i => $i * $i))", "(#2 (chop (%int%) (%il%)))", "(map2 (fn $x => fn $y => $x - $y) (%il%) (%il%))",
    "(insert (op =) (%int%) (%il%))", "(remove (op =) (%int%) (%il%))", "(Par_List.map (fn $x => $x * 3) (%il%))"]),
  ("sl",
   ["[%string%, %string%]", "(space_explode \",\" (%string%))", "(map string_of_int (%il%))", "(String.fields (fn $c => $c = %char-+c:char%) (%string%))",
    "(String.tokens Char.isSpace (%string%))", "(sort string_ord (%sl%))", "(sort_distinct fast_string_ord (%sl%))", "(Symbol.explode (%string%))"]),
  ("io",
   ["(SOME (%int%))", "(try hd (%il%))", "(Inttab.lookup (fold (fn $x => Inttab.update ($x, $x * 2)) (%il%) Inttab.empty) (%int%))",
    "(Option.map #1 (Inttab.min (fold (fn $x => Inttab.update ($x, ())) (%il%) Inttab.empty)))", "(Option.map (%fn%) (%io%))",
    "(find_first (fn $x => $x > %int-+x:int%) (%il%))", "(try (fn $x => %int-+x:int%) (%int%))", "(if %bool% then SOME (%int%) else NONE)", "(Int.fromString (%string%))",
    "(AList.lookup (op =) [(1, %int%), (2, 5)] (%int%))", "(get_first (fn $x => if $x > 1 then SOME ($x + 1) else NONE) (%il%))"]),
  ("pair",
   ["(%int%, %int%)", "(swap (%pair%))", "(apfst (%fn%) (%pair%))", "(apsnd (fn _ => %int-%) (%pair%))", "(%pair% |>> (%fn%) ||> (%fn%))", "(Integer.div_mod (%int%) (%int%))",
    "(IntInf.divMod (%int%, %int%))", "(IntInf.quotRem (%int%, %int%))"]),
  ("tree", ["(Num (%int%))", "(Node (%tree%, %int%, %tree%))", "(mirror (%tree%))", "(Node (Leaf, %int%, Num (%int%)))"]),
  ("vec",
   ["(Vector.fromList (%il%))", "(Vector.tabulate (%?0|2|~1%, fn $i => $i + %int-+i:int%))", "(Vector.map (%fn%) (%vec%))", "(Vector.concat [%vec%, %vec%])", "(Array.vector arr)",
    "(Vector.update (%vec%, %int%, %int%))"]),
  ("fn",
   ["(fn $x => %int+x:int%)", "(fn $x => %int+x:int%)", "(fn 0 => %.int% | $x => %int+x:int%)", "(K (%int%))", "(let val $c = %int% in fn $x => $c + %int+x:int% end)", "(add2 (%int%))",
    "((%.fn%) o (%.fn%))", "(fn 1 => 2)", "(curry (op -) (%int%))", "((%fn2%) (%int%))", "(%fn% #> %.fn%)"]),
  ("fn2",
   ["(fn $x => let val $c = %int+x:int% in fn $y => %int+x:int+c:int+y:int% end)", "(fn $x => (%unit+x:int%; let val $c = 1 in fn $y => %int+x:int+c:int+y:int% end))",
    "(fn 0 => u | $x => let val $c = %int+x:int% in fn $y => %int+x:int+c:int+y:int% end)", "(fn $x => fn $y => let val $c = 2 in %int+x:int+y:int+c:int% end)", "(K (%fn%))",
    "(t %#% (%.fn2%))", "(let val $c = %int% in fn $x => fn $y => %int+x:int+y:int+c:int% end)", "(fn $x => raise B $x)", "(fn $x => (if %bool+x:int% then %.fn% else raise A))"]),
  ("unit",
   ["(r1 := %int%)", "(r2 := %int%)", "(rs := %string%)", "(rl := %il%)", "(Array.update (arr, %int%, %int%))", "(ignore (%int%))", "(ignore (%string%))", "(ignore (%il%))",
    "(ignore (%real%))", "(if %bool% then %unit% else ())", "(List.app (fn $x => %unit-+x:int%) (%il%))", "(Unsynchronized.change r1 (%fn%))", "(Array.modify (%fn%) arr)",
    "(if %bool% then () else %unit%)", "(Option.app (fn $x => r2 := $x + %int-+x:int%) (%io%))"])];

val constants =
 [("int", ["0", "1", "2", "~1", "3", "7", "10", "~7", "0", "1", "2", "~1", "3", "7", "10", "~7", "0", "1", "2", "~1", "3", "7", "10", "~7", "0", "1", "2", "100", "255", "256",
    "65536", "536870911", "536870912", "1073741823", "1073741824", "~1073741824", "~1073741825", "2147483647", "2147483648", "~2147483648", "4294967295", "4294967296",
    "4611686018427387904", "9223372036854775807", "18446744073709551616", "~9223372036854775808"]),
  ("bool", ["true", "false"]),
  ("string", ["\"\"", "\"a\"", "\"abc\"", "\"\\092<open>\"", "\"a,b,,c\"", "\" \"", "\"\\n\"", "\"\\255\"", "\"\\000\"", "\"12\"", "\"~5\"", "\"0x1F\"", "\"hello world\""]),
  ("real", ["0.0", "(~0.0)", "1.0", "(~1.5)", "2.5", "0.5", "1E10", "1E~10", "(1.0 / 0.0)", "(~1.0 / 0.0)", "(0.0 / 0.0)", "1E308", "123456.789", "0.1", "3.0", "1E22", "4.35"]),
  ("word", ["0w0", "0w1", "0w2", "0w31", "0w255", "0wx3FFFFFFF", "0wx7FFFFFFF", "0w7", "0w30"]),
  ("char", ["#\"a\"", "#\"\\000\"", "#\"\\255\"", "#\"Z\"", "#\"0\"", "#\" \"", "#\"\\127\"", "#\"\\128\""]),
  ("il", ["[]", "[1]", "[1, 2, 3]", "[3, 1, 2]", "[0, 0]"]), ("io", ["NONE", "(SOME 1)", "(SOME 0)"]), ("pair", ["(1, 2)", "(0, ~1)"]), ("unit", ["()"]),
  ("tree", ["Leaf", "(Num 1)", "(Num 0)", "(Node (Leaf, 1, Num 2))"]), ("sl", ["[]", "[\"a\"]", "[\"b\", \"a\", \"b\"]"]),
  ("vec", ["(Vector.fromList [])", "(Vector.fromList [1, 2])"]), ("fn", ["(fn x => x)", "(fn _ => 0)", "(fn x => x + 1)"]),
  ("fn2", ["(fn x => fn y => x + y)", "(fn x => fn _ => x)", "(fn _ => u)", "(curry (op -))", "add2", "(fn x => if x > 1 then u else (fn y => y))"])];

(*in ML, and how they are shown*)
val types =
 [("int", "int"), ("bool", "bool"), ("string", "string"), ("il", "int list"), ("io", "int option"), ("tree", "tree"), ("pair", "int * int"), ("unit", "unit"),
  ("fn", "int -> int"), ("fn2", "int -> int -> int")];
val shows =
 [("int", "string_of_int"), ("bool", "Bool.toString"), ("string", "String.toString"), ("real", "show_real"), ("word", "Word.toString"), ("char", "(string_of_int o Char.ord)"),
  ("il", "show_il"), ("io", "show_io"), ("pair", "show_pair"), ("unit", "show_unit"), ("tree", "show_tree"), ("sl", "(commas o map String.toString)"), ("vec", "show_vec")];


(* expressions *)

type env = {names: (string * string) list, funs: (string * string list * string) list};  (*names with their types in front*)

val tags = Unsynchronized.ref 0;
val names = Unsynchronized.ref 0;
fun tag () = string_of_int (Unsynchronized.inc tags);
fun fresh c = String.str c ^ "_" ^ string_of_int (Unsynchronized.inc names);
fun the_forms tab ty = the (AList.lookup (op =) tab ty);
fun bind vars ({names, funs}: env) : env = {names = vars @ names, funs = funs};

fun tagged percent e = if chance percent then "(t " ^ tag () ^ " (" ^ e ^ "))" else e;

fun leaf ({names, ...}: env) ty =
  (case filter (fn (t, _) => t = ty) names of
    [] => pick (the_forms constants ty)
  | mine => if chance 70 then #2 (pick mine) else pick (the_forms constants ty));

fun expr env depth ty =
  if depth <= 0 then tagged 25 (leaf env ty)
  else if chance 30 then fill env depth ty (pick general)
  else tagged 30 (fill env depth ty (pick (the_forms own ty)))

and call (env: env) depth ty =
  (case #funs env of
    [] => expr env (depth - 1) ty
  | funs =>
      let
        val (f, args, res) = pick funs;
        val text = f ^ implode (map (fn a => " (" ^ expr env (depth - 2) a ^ ")") args);
      in if res = ty then "(" ^ text ^ ")" else "(" ^ text ^ "; " ^ expr env (depth - 1) ty ^ ")" end)

and fill env depth wanted template =
  let
    val table = Unsynchronized.ref ([]: (char * string) list);
    fun name c =
      (case AList.lookup (op =) (! table) c of
        SOME s => s
      | NONE => let val s = fresh c in (table := (c, s) :: ! table; s) end);
    fun plain (#"$" :: c :: cs) = name c :: plain cs
      | plain (c :: cs) = String.str c :: plain cs
      | plain [] = [];
    fun var s =
      (case space_explode ":" s of
        [x, ty] => (ty, if String.isPrefix "!" x then "(! " ^ name (String.sub (x, 1)) ^ ")" else name (String.sub (x, 0)))
      | _ => raise Fail ("template " ^ template));
    fun hole s =
      let val rest = String.extract (s, 1, NONE) in
        (case String.sub (s, 0) of
          #"#" => tag ()
        | #"?" => pick (space_explode "|" rest)
        | #"." => leaf env (if rest = "*" then wanted else rest)
        | #"@" => call env depth wanted
        | _ =>
            (case space_explode "+" s of
              ty :: vars =>
                let
                  val smaller = String.isSuffix "-" ty;
                  val ty = perhaps (try (unsuffix "-")) ty;
                in expr (bind (map var vars) env) (depth - (if smaller then 2 else 1)) (if ty = "*" then wanted else ty) end
            | [] => raise Fail ("template " ^ template)))
      end;
    fun parts (a :: b :: rest) = implode (plain (String.explode a)) :: hole b :: parts rest
      | parts [a] = [implode (plain (String.explode a))]
      | parts [] = [];
  in implode (parts (space_explode "%" template)) end;


(* programs *)

val state =
  "exception A; exception B of int; exception C of int * string;\n" ^
  "val r1 = Unsynchronized.ref 1; val r2 = Unsynchronized.ref 0; val rs = Unsynchronized.ref \"s\"; val rl = Unsynchronized.ref [2, 1]; val arr = Array.array (3, 1);\n";

fun function env =
  let
    val f = fresh #"g";
    val args = times (between 1 3) (fn _ => pick ["int", "int", "bool", "string", "il", "io", "tree", "pair", "fn", "fn2"]);
    val res = pick ["int", "int", "bool", "string", "il", "unit", "io"];
    val vars = map (fn ty => (ty, fresh #"a")) args;
    val pars = implode (map (fn (ty, x) => " (" ^ x ^ ": " ^ the_forms types ty ^ ")") vars);
    val xs = implode (map (fn (_, x) => " " ^ x) vars);
    val body = expr (bind vars env) 3 res;
    val text =
      if chance 60 then "fun " ^ f ^ pars ^ " = " ^ body ^ ";\n"
      else
        let val z = fresh #"z" in
          "fun " ^ f ^ "_ 0" ^ pars ^ " = " ^ body ^ "\n  | " ^ f ^ "_ " ^ z ^ pars ^ " = (" ^ expr (bind vars env) 2 (pick ["unit", "int"]) ^ "; " ^
            f ^ "_ (" ^ z ^ " - 1)" ^ xs ^ ");\nfun " ^ f ^ xs ^ " = " ^ f ^ "_ 2" ^ xs ^ ";\n"
        end;
  in (text, {names = #names env, funs = (f, args, res) :: #funs env}: env) end;

fun value env =
  let
    val ty = pick ["int", "bool", "string", "il", "io"];
    val x = fresh #"d";
    val text = "val " ^ x ^ ": " ^ the_forms types ty ^ " = (" ^ expr env 2 ty ^ ") handle _ => " ^ hd (the_forms constants ty) ^ ";\n";
  in (text, bind [(ty, x)] env) end;

fun several 0 _ env = ("", env)
  | several n make env = let val (a, env) = make env; val (b, env) = several (n - 1) make env in (a ^ b, env) end;

fun program i =
  let
    val _ = (tags := 0; names := 0);
    val number = string_of_int i;
    val inner: env = {names = [("int", "n")], funs = []};
    val functor_text =
      "functor Fun" ^ number ^ " (val n: int; val f: int -> int) =\nstruct\nopen Help;\n" ^ state ^ "val _ = t " ^ tag () ^ " n; val m = (" ^ expr inner 3 "int" ^
        ") handle _ => 4; val _ = (" ^ expr inner 3 "unit" ^ ") handle _ => (); fun g x = (t " ^ tag () ^ " x; f x + n) handle _ => 5;\nend;\n\n";
    val env: env = {names = [("int", "(! r1)")], funs = []};
    val (functions, env) = several (between 3 6) function env;
    val (values, env) = several (between 2 4) value env;
    val s =
      "structure S = struct val a = (" ^ expr env 2 "int" ^ ") handle _ => 1; local val _ = (" ^ expr env 2 "unit" ^ ") handle _ => (); in val b = (t " ^ tag () ^
        " a, (" ^ expr env 2 "int" ^ ") handle _ => 2); end; structure N = struct val c = t " ^ tag () ^ " (a + 1) end; end;\n";
    val env = bind [("int", "S.a"), ("pair", "S.b"), ("int", "S.N.c")] env;
    val f =
      "structure F1 = Fun" ^ number ^ "(val n = (" ^ expr env 2 "int" ^ ") handle _ => 3; fun f x = x * 2);\n" ^
      "structure F2 = Fun" ^ number ^ "(val n = F1.m; fun f x = x + F1.g 1);\n";
    val env = bind [("int", "F1.m"), ("int", "F2.m")] env;
    fun test j =
      let val (ty, show) = pick shows
      in "  test (reset_state, after, text) (\"P" ^ number ^ "." ^ string_of_int j ^ "\", fn () => " ^ show ^ " (" ^ expr env (between 3 5) ty ^ "));\n" end;
    val tests = implode (times (between 12 20) test);
  in
    functor_text ^ "structure P" ^ number ^ " =\nstruct\nopen Help;\nval _ = reset ();\n" ^ state ^
    "structure F1 = struct exception A; exception B of int end; structure F2 = struct exception A; exception B of int end;\n" ^
    functions ^ values ^ s ^ f ^
    "val loaded = snapshot (); val state = (! r1, ! r2, ! rs, ! rl);\n" ^
    "fun reset_state () = (r1 := #1 state; r2 := #2 state; rs := #3 state; rl := #4 state; Array.modifyi (fn (i, _) => i) arr);\n" ^
    "fun after () = \" \" ^ string_of_int (! r1) ^ \" \" ^ string_of_int (! r2) ^ \" \" ^ String.toString (! rs) ^ \" \" ^ show_il (! rl) ^ \" \" ^ show_il (Array.foldr (op ::) [] arr);\n" ^
    "fun text A = SOME \"A\" | text (B n) = SOME (\"B \" ^ string_of_int n) | text (C (n, s)) = SOME (\"C \" ^ string_of_int n ^ String.toString s) | text _ = NONE;\n" ^
    "fun run () =\n (start \"P" ^ number ^ "\" loaded;\n" ^ tests ^ "  ());\nend;\n"
  end;

end;
