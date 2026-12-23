(*  Title:      prim.ML

What the compiler and its runtime system do themselves, and the functions of sml/runtime that do it here.
*)

structure Prim =
struct

open Core Blood;

type info = {args: rep list, ret: rep, fails: bool, os: bool, alloc: bool, gen: bx list -> bx};

val vm = T "vm";
val mvm = T "mut vm";

fun plain f args ret : info = {args = args, ret = ret, fails = false, os = false, alloc = false, gen = fn es => Call (f, es, false)};
fun reads f args ret : info = {args = args, ret = ret, fails = false, os = false, alloc = false, gen = fn es => Call (f, es @ [vm], false)};
fun allocs f args ret : info = {args = args, ret = ret, fails = false, os = false, alloc = true, gen = fn es => Call (f, es @ [mvm], false)};
fun fails f args ret : info = {args = args, ret = ret, fails = true, os = false, alloc = true, gen = fn es => Call (f, es @ [mvm], true)};
fun special args ret gen : info = {args = args, ret = ret, fails = false, os = false, alloc = false, gen = gen};

(*Not here: a clear failure when it is reached.*)
fun missing n args : info =
  {args = args, ret = RV, fails = true, os = false, alloc = true, gen = fn _ => Call ("missing", [T (Static.string n), mvm], true)};

(*Functions of the runtime system that sml/runtime has: whether they can fail, whether they use the system.*)
val rts = Unsynchronized.ref (Symtab.empty: (bool * bool) Symtab.table);

val VV = [RV, RV];

(*Primitives that call functions of ML, or wait for other threads.*)
val calling = ["PolyReadProgram", "PolyRunProgram", "PolyCompilerResult", "PrettyAt", "MakeStringAt",
  "PolyThreadMutexBlock", "PolyThreadCondVarWait", "PolyThreadCondVarWaitUntil", "PolyPollIODescriptors", "PolyBasicIOGeneral"];
fun may_collect n = member (op =) calling n;

fun comparison pre name =
  (case name of
    "<" => SOME (plain (pre ^ ".lt") VV RB) | ">" => SOME (plain (pre ^ ".gt") VV RB)
  | "<=" => SOME (plain (pre ^ ".le") VV RB) | ">=" => SOME (plain (pre ^ ".ge") VV RB) | _ => NONE);
fun comparison_vm pre name =
  (case name of
    "<" => SOME (reads (pre ^ ".lt") VV RB) | ">" => SOME (reads (pre ^ ".gt") VV RB)
  | "<=" => SOME (reads (pre ^ ".le") VV RB) | ">=" => SOME (reads (pre ^ ".ge") VV RB) | _ => NONE);

fun word name =
  (case name of
    "+" => SOME (plain "Word.add" VV RV) | "-" => SOME (plain "Word.sub" VV RV) | "*" => SOME (plain "Word.mul" VV RV)
  | "div" => SOME (plain "Word.quot" VV RV) | "mod" => SOME (plain "Word.rem" VV RV)
  | "<<" => SOME (plain "Word.shl" VV RV) | ">>" => SOME (plain "Word.shr" VV RV) | "~>>" => SOME (plain "Word.sar" VV RV)
  | "andb" => SOME (plain "Word.andb" VV RV) | "orb" => SOME (plain "Word.orb" VV RV) | "xorb" => SOME (plain "Word.xorb" VV RV)
  | "toLargeWord" => SOME (allocs "Word.to_large" [RV] RV) | "toLargeWordX" => SOME (allocs "Word.to_large_x" [RV] RV)
  | "~" => SOME (plain "Word.neg" [RV] RV)
  | _ => comparison "Word" name);

fun large_word name =
  (case name of
    "+" => SOME (allocs "LargeWord.add" VV RV) | "-" => SOME (allocs "LargeWord.sub" VV RV) | "*" => SOME (allocs "LargeWord.mul" VV RV)
  | "div" => SOME (allocs "LargeWord.quot" VV RV) | "mod" => SOME (allocs "LargeWord.rem" VV RV)
  | "<<" => SOME (allocs "LargeWord.shl" VV RV) | ">>" => SOME (allocs "LargeWord.shr" VV RV) | "~>>" => SOME (allocs "LargeWord.sar" VV RV)
  | "andb" => SOME (allocs "LargeWord.andb" VV RV) | "orb" => SOME (allocs "LargeWord.orb" VV RV) | "xorb" => SOME (allocs "LargeWord.xorb" VV RV)
  | "fromLargeWord" => SOME (reads "Word.from_large" [RV] RV)
  | _ => comparison_vm "LargeWord" name);

fun fixed name =
  (case name of
    "+" => SOME (fails "Fixed.add" VV RV) | "-" => SOME (fails "Fixed.sub" VV RV) | "*" => SOME (fails "Fixed.mul" VV RV)
  | "quot" => SOME (fails "Fixed.quot" VV RV) | "rem" => SOME (fails "Fixed.rem" VV RV)
  | "~" => SOME (fails "Fixed.neg" [RV] RV)
  | "fromFixedInt" => SOME (allocs "Real.from_fixed" [RV] RV)
  | _ => comparison "Fixed" name);

fun int name =
  (case name of
    "+" => SOME (allocs "Int.add" VV RV) | "-" => SOME (allocs "Int.sub" VV RV) | "*" => SOME (allocs "Int.mul" VV RV)
  | "~" => SOME (allocs "Int.neg" [RV] RV) | "abs" => SOME (allocs "Int.abs" [RV] RV)
  | "div" => SOME (fails "Int.div_" VV RV) | "mod" => SOME (fails "Int.mod_" VV RV)
  | _ => comparison_vm "Int" name);

fun real pre name =
  (case name of
    "+" => SOME (allocs (pre ^ ".add") VV RV) | "-" => SOME (allocs (pre ^ ".sub") VV RV) | "*" => SOME (allocs (pre ^ ".mul") VV RV)
  | "/" => SOME (allocs (pre ^ ".div_") VV RV) | "~" => SOME (allocs (pre ^ ".neg") [RV] RV) | "abs" => SOME (allocs (pre ^ ".abs") [RV] RV)
  | "==" => SOME (reads (pre ^ ".eq") VV RB) | "unordered" => SOME (reads (pre ^ ".unordered") VV RB)
  | "floorFix" => SOME (fails (pre ^ ".floor_fix") [RV] RV) | "ceilFix" => SOME (fails (pre ^ ".ceil_fix") [RV] RV)
  | "truncFix" => SOME (fails (pre ^ ".trunc_fix") [RV] RV) | "roundFix" => SOME (fails (pre ^ ".round_fix") [RV] RV)
  | "fromReal" => SOME (allocs "Real32.from_real" [RV] RV) | "toLarge" => SOME (allocs "Real32.to_real" [RV] RV)
  | _ => comparison_vm pre name);

(*Arithmetic of arbitrary precision comes with the function for the slow case, which is not needed.*)
fun drop_third f =
  let val {args, ret, fails, os, alloc, gen} : info = f
  in {args = args @ [RV], ret = ret, fails = fails, os = os, alloc = alloc, gen = fn es => gen (take 2 es)} : info end;

fun is_const (T s) = String.isPrefix "num(" s | is_const _ = false;

fun equal_int [a, b] =
      if is_const a orelse is_const b then Op ("==", a, b) else Call ("Int.eq", [a, b, vm], false)
  | equal_int _ = raise Fail "equal_int";

fun other name nargs =
  (case name of
    "eq.int" => SOME (special VV RB equal_int)
  | "neq.int" => SOME (special VV RB (fn es => (case equal_int es of Op ("==", a, b) => Op ("!=", a, b) | e => Not e)))
  | "eq.string" => SOME (reads "str_eq" VV RB)
  | "neq.string" => SOME (special VV RB (fn es => Not (Call ("str_eq", es @ [vm], false))))
  | "eq.imm" => SOME (special VV RB (fn es => Op ("==", hd es, List.last es)))
  | "neq.imm" => SOME (special VV RB (fn es => Op ("!=", hd es, List.last es)))
  | "eq.bool" => SOME (special [RB, RB] RB (fn es => Op ("==", hd es, List.last es)))
  | "neq.bool" => SOME (special [RB, RB] RB (fn es => Op ("!=", hd es, List.last es)))
  | "eq" => SOME (reads "equal" VV RB)
  | "neq" => SOME (special VV RB (fn es => Not (Call ("equal", es @ [vm], false))))
  | "ref.get" => SOME (special [RV] RV (fn es => Call ("get", es @ [T "mem"], false)))
  | "not" => SOME (special [RB] RB (fn es => Not (hd es)))
  | "add" => SOME (drop_third (allocs "Int.add" VV RV))
  | "subtract" => SOME (drop_third (allocs "Int.sub" VV RV))
  | "multiply" => SOME (drop_third (allocs "Int.mul" VV RV))
  | "less" => SOME (drop_third (reads "Int.lt" VV RB))
  | "lessEq" => SOME (drop_third (reads "Int.le" VV RB))
  | "greater" => SOME (drop_third (reads "Int.gt" VV RB))
  | "greaterEq" => SOME (drop_third (reads "Int.ge" VV RB))
  | "unsafeCast" => SOME (special [RV] RV hd)
  | "isShort" => SOME (special [RV] RB (fn es => Not (Meth (hd es, "ptr", []))))
  | "pointerEq" => SOME (special VV RB (fn es => Op ("==", hd es, List.last es)))
  | "loadWord" => SOME (reads "load_word" VV RV)
  | "loadWordFromImmutable" => SOME (reads "load_word" VV RV)
  | "loadByte" => SOME (reads "load_byte" VV RV)
  | "loadByteFromImmutable" => SOME (reads "load_byte" VV RV)
  | "loadUntagged" => SOME (reads "load_untagged" VV RV)
  | "loadUntaggedFromImmutable" => SOME (reads "load_untagged" VV RV)
  | "storeWord" =>
      SOME (special [RV, RV, RV] RU
        (fn [r, T "word(0)", x] => Call ("set", [r, x, mvm], false) | es => Call ("store_word", es @ [mvm], false)))
  | "storeWordInitialise" => SOME (special [RV, RV, RV] RU (fn es => Call ("store_word", es @ [mvm], false)))
  | "storeByte" => SOME (reads "store_byte" [RV, RV, RV] RU)
  | "storeByteInitialise" => SOME (reads "store_byte" [RV, RV, RV] RU)
  | "storeUntagged" => SOME (reads "store_untagged" [RV, RV, RV] RU)
  | "moveBytes" => SOME (reads "move_bytes" [RV, RV, RV, RV, RV] RU)
  | "moveWords" => SOME (special [RV, RV, RV, RV, RV] RU (fn es => Call ("move_words", es @ [mvm], false)))
  | "byteVectorEqual" => SOME (reads "bytes_equal" [RV, RV, RV, RV, RV] RB)
  | "byteVectorCompare" => SOME (reads "bytes_compare" [RV, RV, RV, RV, RV] RV)
  | "allocateByteMemory" => SOME (allocs "new_bytes" VV RV)
  | "allocateWordMemory" => SOME (allocs "new_words" [RV, RV, RV] RV)
  | "clearMutableBit" => SOME (reads "freeze" [RV] RU)
  | "memoryCellLength" => SOME (reads "cell_length" [RV] RV)
  | "setOnEntry" => SOME (special [RV] RU (fn _ => T "()"))
  | "setOnExit" => SOME (special [RV] RU (fn _ => T "()"))
  | "setOnExitException" => SOME (special [RV] RU (fn _ => T "()"))
  | "setOnBreakPoint" => SOME (special [RV] RU (fn _ => T "()"))
  | "touch" => SOME (special [RV] RU (fn _ => T "()"))
  | "bytesPerWord" => SOME (special [] RV (fn _ => T "word(4)"))
  | "self" => SOME (special [] RV (fn _ => Meth (vm, "thread", [])))
  | "createMutex" => SOME (allocs "new_mutex" [] RV)
  | "lockMutex" => SOME (reads "lock_mutex" [RV] RB)
  | "tryLockMutex" => SOME (reads "try_lock_mutex" [RV] RB)
  | "unlockMutex" => SOME (reads "unlock_mutex" [RV] RB)
  | "cpuPause" => SOME (special [] RU (fn _ => Call ("cpu_pause", [vm], false)))
  | "OAddPretty" => SOME (special [RV] RU (fn _ => T "()"))
  | "OAddOverload" => SOME (special VV RU (fn _ => T "()"))
  | "compilerVersion" => SOME (special [] RV (fn _ => T (Static.string "Poly/ML 5.9.1 Release")))
  | "compilerVersionNumber" => SOME (special [] RV (fn _ => T "num(591)"))
  | "PrettyAt" => SOME {args = [RV, RV, RV], ret = RV, fails = true, os = true, alloc = true, gen = fn es => Call ("pretty_type", es @ [mvm], true)}
  | "MakeStringAt" => SOME {args = [RV, RV], ret = RV, fails = true, os = true, alloc = true, gen = fn es => Call ("make_string", es @ [mvm], true)}
  | "intIsArbitraryPrecision" => SOME (special [] RB (fn _ => T "true"))
  | _ => NONE);

fun info ("TypeNumber", ty) : info = special [] RV (fn _ => T ("num(" ^ string_of_int (Types.number ty) ^ ")"))
  | info (n, ty) =
  let
    val base = List.last (Elab.split_path n);
    val (arg, _) = (case ty of Dump.TFun (a, r) => (a, r) | t => (Dump.TRec [], t));
    val nargs =
      (case ty of
        Dump.TFun _ => Elab.prim_size n ty
      | _ => if n = "PolyCompilerResult" then 2 else if may_collect n then 1 else 0);
    val desc = Elab.ty_desc (case arg of Dump.TRec ((_, a) :: _) => a | a => a);
    val vs = replicate nargs RV;
    val by_type =
      (case desc of
        "word" => word base
      | "LargeWord.word" => large_word base
      | "FixedInt.int" => fixed base
      | "IntInf.int" => int base
      | "char" => comparison "Char" base
      | "real" => real "Real" base
      | "Real32.real" => real "Real32" base
      | _ =>
          (*types of the basis library that are made of these*)
          if String.isPrefix "Word." n then word base
          else if String.isPrefix "LargeWord." n then large_word base
          else if String.isPrefix "real@" desc orelse String.isSubstring "Real32" n then real "Real32" base else NONE);
  in
    (case other base nargs of
      SOME i => i
    | NONE =>
        (case other n nargs of
          SOME i => i
        | NONE =>
            (case by_type of
              SOME i => i
            | NONE =>
                if String.isPrefix "Poly" n andalso not (String.isPrefix "PolyML" n) then
                  (case Symtab.lookup (! rts) n of
                    SOME (fails, os) =>
                      {args = vs, ret = RV, fails = fails, os = os, alloc = true, gen = fn es => Call ("Rts." ^ n, es @ [mvm], fails)}
                  | NONE => missing n vs)
                else if is_none (try (fn Dump.TFun _ => ()) ty) then
                  (*constants of the compiler's own structures*)
                  special [] RV (fn _ => T "unit")
                else missing n vs)))
  end;

end;
