(*  Title:      tests/numbers.ML

Arithmetic, text and characters of the library around all limits. The program makes its numbers itself, always the same ones, and writes
one line for each answer.
*)

structure Main =
struct

val seed = Unsynchronized.ref 12345;
fun next () = (seed := (! seed * 1103515245 + 12345) mod 2147483648; ! seed div 65536);
fun below n = next () mod n;
fun pick l = nth l (below (length l));
fun digit () = (case below 7 of 0 => 0 | 1 => 4294967295 | 2 => 1 | 3 => 2147483648 | 4 => 4294967294 | 5 => 2147483647 | _ => next () * 65536 + next ());
fun digits 0 = 0 | digits k = digits (k - 1) * 4294967296 + digit ();
fun number () =
  let
    val n = (case below 5 of 0 => below 70000 | 1 => IntInf.<< (1, Word.fromInt (below 140)) | _ => digits (below 7));
    val n = n + pick [0, 0, 0, 1, ~1, 2];
  in if below 2 = 0 then n else ~ n end;

fun line name args f =
  let val res = f () handle exn => "raised " ^ General.exnName exn
  in TextIO.print (name ^ " " ^ space_implode " " args ^ ": " ^ res ^ "\n") end;
fun bool b = if b then "true" else "false";
fun order LESS = "less" | order EQUAL = "equal" | order GREATER = "greater";
fun pair (a, b) = Int.toString a ^ " " ^ Int.toString b;
fun times n f = if n = 0 then () else (f (); times (n - 1) f);

fun integers () =
  let
    val a = number (); val b = number (); val w = Word.fromInt (below 100);
    val x = [Int.toString a, Int.toString b];
    fun int name f = line name x (fn () => Int.toString (f (a, b)));
    val _ = int "+" (op +); val _ = int "-" (op -); val _ = int "*" (op * );
    val _ = int "div" (op div); val _ = int "mod" (op mod); val _ = int "quot" IntInf.quot; val _ = int "rem" IntInf.rem;
    val _ = line "divMod" x (fn () => pair (IntInf.divMod (a, b))); val _ = line "quotRem" x (fn () => pair (IntInf.quotRem (a, b)));
    (*Poly/ML 5.9.1 stops with an internal error if a negative result needs one more digit than the arguments*)
    fun small n = n mod 1152921504606846976 - 576460752303423488;
    val (a', b') = if a >= 0 andalso b >= 0 then (a, b) else (small a, small b);
    fun bits name f = line name [Int.toString a', Int.toString b'] (fn () => Int.toString (f (a', b')));
    val _ = bits "andb" IntInf.andb; val _ = bits "orb" IntInf.orb; val _ = bits "xorb" IntInf.xorb;
    val _ = int "min" Int.min; val _ = int "max" Int.max; val _ = int "gcd" (fn (a, b) => Integer.gcd a b); val _ = int "lcm" (fn (a, b) => Integer.lcm a b);
    val _ = line "compare" x (fn () => order (Int.compare (a, b)) ^ bool (a < b) ^ bool (a <= b) ^ bool (a > b) ^ bool (a >= b) ^ bool (a = b) ^ bool (a = a + 0) ^ bool (Int.sameSign (a, b)));
    val y = [Int.toString a, Word.toString w];
    val _ = line "<<" y (fn () => Int.toString (IntInf.<< (a, w))); val _ = line "~>>" y (fn () => Int.toString (IntInf.~>> (a, w)));
    val z = [Int.toString a];
    val _ = line "one" z (fn () => Int.toString (~ a) ^ " " ^ Int.toString (abs a) ^ " " ^ Int.toString (IntInf.notb a) ^ " " ^ Int.toString (Int.sign a));
    val _ = line "log2" z (fn () => Int.toString (IntInf.log2 a));
    val _ = line "pow" z (fn () => Int.toString (IntInf.pow (a, below 6 - 1)));
    val _ = line "text" z (fn () => Int.fmt StringCvt.HEX a ^ " " ^ Int.fmt StringCvt.OCT a ^ " " ^ Int.fmt StringCvt.BIN a);
    val _ = line "read" z (fn () => (case (Int.fromString (Int.toString a ^ "x"), StringCvt.scanString (Int.scan StringCvt.HEX) (Int.fmt StringCvt.HEX a)) of (SOME c, SOME d) => bool (a = c) ^ bool (a = d) | _ => "none"));
    val _ = line "to real" z (fn () => Real.fmt (StringCvt.SCI (SOME 17)) (Real.fromInt a));
    val _ = line "to word" z (fn () => Word.toString (Word.fromInt a) ^ " " ^ LargeWord.toString (LargeWord.fromInt a) ^ " " ^ Word8.toString (Word8.fromInt a) ^ " " ^ Word32.toString (Word32.fromInt a));
    val _ = line "fixed" x (fn () => Int.toString (FixedInt.toInt (FixedInt.* (FixedInt.fromInt a, FixedInt.fromInt b))));
    val _ = line "fixed+" z (fn () => Int.toString (FixedInt.toInt (FixedInt.+ (FixedInt.fromInt a, FixedInt.fromInt 5))));
  in () end;

fun words () =
  let
    val a = Word.fromInt (number ()); val b = Word.fromInt (number ()); val s = Word.fromInt (below 40);
    val c = LargeWord.fromInt (number ()); val d = LargeWord.fromInt (number ()); val r = Word.fromInt (below 70);
    val e = Word8.fromInt (number ()); val f = Word8.fromInt (number ());
    val x = [Word.toString a, Word.toString b, Word.toString s]; val y = [LargeWord.toString c, LargeWord.toString d, Word.toString r]; val z = [Word8.toString e, Word8.toString f, Word.toString s];
    fun w name f = line ("word " ^ name) x (fn () => Word.toString (f ()));
    fun l name f = line ("large " ^ name) y (fn () => LargeWord.toString (f ()));
    fun b8 name f = line ("byte " ^ name) z (fn () => Word8.toString (f ()));
    val _ = w "+" (fn () => a + b); val _ = w "-" (fn () => a - b); val _ = w "*" (fn () => a * b); val _ = w "div" (fn () => a div b); val _ = w "mod" (fn () => a mod b);
    val _ = w "<<" (fn () => Word.<< (a, s)); val _ = w ">>" (fn () => Word.>> (a, s)); val _ = w "~>>" (fn () => Word.~>> (a, s));
    val _ = w "andb" (fn () => Word.andb (a, b)); val _ = w "orb" (fn () => Word.orb (a, b)); val _ = w "xorb" (fn () => Word.xorb (a, b)); val _ = w "notb" (fn () => Word.notb a); val _ = w "~" (fn () => Word.~ a);
    val _ = line "word to" x (fn () => Int.toString (Word.toInt a) ^ " " ^ Int.toString (Word.toIntX a) ^ " " ^ LargeWord.toString (Word.toLarge a) ^ " " ^ LargeWord.toString (Word.toLargeX a) ^ " " ^ order (Word.compare (a, b)) ^ bool (a < b) ^ bool (a >= b));
    val _ = l "+" (fn () => c + d); val _ = l "-" (fn () => c - d); val _ = l "*" (fn () => c * d); val _ = l "div" (fn () => c div d); val _ = l "mod" (fn () => c mod d);
    val _ = l "<<" (fn () => LargeWord.<< (c, r)); val _ = l ">>" (fn () => LargeWord.>> (c, r)); val _ = l "~>>" (fn () => LargeWord.~>> (c, r));
    val _ = l "andb" (fn () => LargeWord.andb (c, d)); val _ = l "orb" (fn () => LargeWord.orb (c, d)); val _ = l "xorb" (fn () => LargeWord.xorb (c, d)); val _ = l "notb" (fn () => LargeWord.notb c);
    val _ = line "large to" y (fn () => Int.toString (LargeWord.toInt c) ^ " " ^ Int.toString (LargeWord.toIntX c) ^ " " ^ Word.toString (Word.fromLarge c) ^ " " ^ order (LargeWord.compare (c, d)) ^ bool (c < d) ^ bool (c = d));
    val _ = b8 "+" (fn () => e + f); val _ = b8 "-" (fn () => e - f); val _ = b8 "*" (fn () => e * f); val _ = b8 "div" (fn () => e div f); val _ = b8 "mod" (fn () => e mod f);
    val _ = b8 "<<" (fn () => Word8.<< (e, s)); val _ = b8 ">>" (fn () => Word8.>> (e, s)); val _ = b8 "~>>" (fn () => Word8.~>> (e, s)); val _ = b8 "notb" (fn () => Word8.notb e);
    val _ = line "byte to" z (fn () => Int.toString (Word8.toInt e) ^ " " ^ Int.toString (Word8.toIntX e) ^ " " ^ order (Word8.compare (e, f)));
  in () end;

val special = [0.0, ~0.0, 1.0, ~1.0, 0.5, 1.5, 2.5, ~0.5, ~1.5, 1.0 / 0.0, ~1.0 / 0.0, 0.0 / 0.0, 1E308, 1E~308, 5E~324, 4503599627370495.5, 9007199254740993.0, 1E22, 1E23, 0.1, 123456789012345680.0, Real.maxFinite, Real.minPos, Real.minNormalPos];
fun real () =
  if below 4 = 0 then pick special
  else
    let
      val m = Real.fromInt (digits 2) / 18446744073709551616.0;
      val x = Real.fromManExp {man = m, exp = (case below 4 of 0 => below 2100 - 1070 | 1 => below 70 | _ => below 20 - 10)};
    in if below 2 = 0 then x else ~ x end;
fun show x = Real.fmt StringCvt.EXACT x;

fun reals () =
  let
    val a = real (); val b = real ();
    val x = [show a, show b]; val y = [show a];
    fun r name f = line ("real " ^ name) x (fn () => show (f ()));
    fun u name f = line ("real " ^ name) y f;
    val _ = r "+" (fn () => a + b); val _ = r "-" (fn () => a - b); val _ = r "*" (fn () => a * b); val _ = r "/" (fn () => a / b); val _ = r "rem" (fn () => Real.rem (a, b));
    val _ = r "min" (fn () => Real.min (a, b)); val _ = r "max" (fn () => Real.max (a, b)); val _ = r "copySign" (fn () => Real.copySign (a, b)); val _ = r "nextAfter" (fn () => Real.nextAfter (a, b));
    val _ = line "real compare" x (fn () => bool (a < b) ^ bool (a <= b) ^ bool (a > b) ^ bool (a >= b) ^ bool (Real.== (a, b)) ^ bool (Real.!= (a, b)) ^ bool (Real.?= (a, b)) ^ bool (Real.unordered (a, b)) ^ order (Real.compare (a, b)));
    val _ = u "class" (fn () => bool (Real.isFinite a) ^ bool (Real.isNan a) ^ bool (Real.isNormal a) ^ bool (Real.signBit a));
    val _ = u "sign" (fn () => Int.toString (Real.sign a));
    val _ = u "floor" (fn () => Int.toString (Real.floor a)); val _ = u "ceil" (fn () => Int.toString (Real.ceil a)); val _ = u "trunc" (fn () => Int.toString (Real.trunc a)); val _ = u "round" (fn () => Int.toString (Real.round a));
    val _ = u "whole" (fn () => show (Real.realFloor a) ^ " " ^ show (Real.realCeil a) ^ " " ^ show (Real.realTrunc a) ^ " " ^ show (Real.realRound a));
    val _ = u "large" (fn () => Int.toString (Real.toLargeInt IEEEReal.TO_NEAREST a) ^ " " ^ Int.toString (Real.toLargeInt IEEEReal.TO_NEGINF a) ^ " " ^ Int.toString (Real.toLargeInt IEEEReal.TO_POSINF a) ^ " " ^ Int.toString (Real.toLargeInt IEEEReal.TO_ZERO a));
    val _ = u "parts" (fn () => let val {man, exp} = Real.toManExp a; val {whole, frac} = Real.split a in show man ^ " " ^ Int.toString exp ^ " " ^ show whole ^ " " ^ show frac end);
    val _ = u "text" (fn () => Real.toString a ^ " " ^ Real.fmt (StringCvt.GEN (SOME (1 + below 17))) a);
    val _ = u "sci" (fn () => Real.fmt (StringCvt.SCI (SOME (below 18))) a ^ " " ^ Real.fmt (StringCvt.SCI NONE) a);
    val _ = u "fix" (fn () => Real.fmt (StringCvt.FIX (SOME (below 12))) a);
    val _ = u "read" (fn () => (case Real.fromString (Real.toString a) of SOME c => show c | NONE => "none") ^ " " ^ (case Real.fromString (Real.fmt (StringCvt.SCI (SOME 16)) a) of SOME c => show c | NONE => "none"));
    val _ = u "sqrt" (fn () => show (Math.sqrt a));
    val _ = u "check" (fn () => show (Real.checkFloat a));
  in () end;

fun text () = String.implode (List.tabulate (below 12, fn _ => (case below 4 of 0 => Char.chr (below 256) | 1 => pick [#" ", #",", #"\n", #"\\", #"\"", #"^", #"0", #"x"] | _ => Char.chr (97 + below 4))));

fun strings () =
  let
    val a = text (); val b = text (); val i = below 14 - 1; val j = below 14 - 1; val c = Char.chr (97 + below 4);
    val x = [String.toString a, String.toString b, Int.toString i, Int.toString j];
    fun s name f = line ("string " ^ name) x (fn () => String.toString (f ()));
    fun l name f = line ("string " ^ name) x (fn () => space_implode "|" (map String.toString (f ())));
    val _ = line "string compare" x (fn () => order (String.compare (a, b)) ^ bool (a < b) ^ bool (a <= b) ^ bool (a = b) ^ bool (String.isPrefix a b) ^ bool (String.isSuffix a b) ^ bool (String.isSubstring a b) ^ order (fast_string_ord (a, b)) ^ order (string_ord (a, b)));
    val _ = s "^" (fn () => a ^ b); val _ = s "substring" (fn () => String.substring (a, i, j)); val _ = s "extract" (fn () => String.extract (a, i, if j < 0 then NONE else SOME j)); val _ = s "sub" (fn () => String.str (String.sub (a, i)));
    val _ = l "fields" (fn () => String.fields (fn d => d = c) a); val _ = l "tokens" (fn () => String.tokens (fn d => d = c) a); val _ = l "explode" (fn () => map String.str (String.explode a));
    val _ = s "map" (fn () => String.map Char.toUpper a); val _ = s "translate" (fn () => String.translate (fn d => if d = c then b else String.str d) a); val _ = s "concatWith" (fn () => String.concatWith a [b, a, b]); val _ = s "implode" (fn () => String.implode (rev (String.explode a)));
    val _ = line "string escapes" x (fn () => String.toCString a ^ " " ^ (case String.fromString (String.toString a) of SOME d => bool (a = d) | NONE => "none") ^ " " ^ (case String.fromCString (String.toCString a) of SOME d => String.toString d | NONE => "none") ^ " " ^ (case String.fromString a of SOME d => String.toString d | NONE => "none"));
    val _ = s "pad" (fn () => StringCvt.padLeft #"." i a ^ StringCvt.padRight #"-" j b);
    val _ = line "read int" x (fn () => (case Int.fromString a of SOME n => Int.toString n | NONE => "none") ^ " " ^ (case Real.fromString a of SOME n => show n | NONE => "none") ^ " " ^ (case Bool.fromString a of SOME n => bool n | NONE => "none") ^ " " ^ (case Word.fromString a of SOME n => Word.toString n | NONE => "none"));
    val sub = Substring.full a;
    val _ = l "substring functions" (fn () => map Substring.string [Substring.triml (abs i) sub, Substring.trimr (abs j) sub, Substring.dropl (fn d => d <> c) sub, Substring.dropr (fn d => d <> c) sub, Substring.takel (fn d => d <> c) sub, Substring.taker (fn d => d <> c) sub, #1 (Substring.position b sub), #2 (Substring.position "a" sub)]);
    val _ = s "slice" (fn () => Substring.string (Substring.slice (sub, i, if j < 0 then NONE else SOME j)));
    val _ = line "sha1" x (fn () => SHA1.rep (SHA1.digest a) ^ " " ^ SHA1.rep (SHA1.digest (replicate_string (below 40) (a ^ b))));
    val v = Byte.stringToBytes a;
    val _ = line "bytes" x (fn () => Int.toString (Word8Vector.length v) ^ " " ^ Word8.toString (Word8Vector.sub (v, i)) ^ " " ^ String.toString (Byte.bytesToString (Word8Vector.update (v, i, 0w65))));
  in () end;

fun characters () =
  List.app (fn i =>
    let val c = Char.chr i in
      line "character" [Int.toString i] (fn () =>
        String.concat (map (fn f => if f c then "1" else "0") [Char.isAlpha, Char.isAlphaNum, Char.isAscii, Char.isCntrl, Char.isDigit, Char.isGraph, Char.isHexDigit, Char.isLower, Char.isPrint, Char.isPunct, Char.isSpace, Char.isUpper]) ^
        " " ^ Char.toString c ^ " " ^ Char.toCString c ^ " " ^ Int.toString (Char.ord (Char.toLower c)) ^ " " ^ Int.toString (Char.ord (Char.toUpper c)) ^ " " ^ Int.toString (Char.ord (Char.succ c)))
    end) (0 upto 255);

fun time () =
  let val n = number () mod 100000000000000; val a = Time.fromMicroseconds n; val k = below 8; val b = Time.fromMilliseconds (below 100000) in
    line "time" [Int.toString n, Int.toString k] (fn () => Time.toString a ^ " " ^ Time.fmt k a ^ " " ^ Int.toString (Time.toMilliseconds a) ^ " " ^ Int.toString (Time.toSeconds a) ^ " " ^ Time.toString (a + b) ^ " " ^ Time.toString (a - b) ^ " " ^ order (Time.compare (a, b)) ^ " " ^ Real.fmt (StringCvt.SCI (SOME 12)) (Time.toReal a))
  end;

fun run () =
 (times 4000 integers; times 2500 words; times 3000 reals; times 2500 strings; characters (); times 1000 time;
  OS.Process.exit OS.Process.success);

end;
