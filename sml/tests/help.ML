(*  Title:      tests/help.ML

What the random programs of effects.ML and shapes.ML use. A program writes one line for each of its tests: what came out, or which
exception, and what happened on the way.
*)

structure Help =
struct

val write: (string -> unit) Unsynchronized.ref = Unsynchronized.ref TextIO.print;


(* effects.ML *)

datatype tree = Leaf | Num of int | Node of tree * int * tree;
fun total Leaf = 0 | total (Num n) = n | total (Node (a, n, b)) = total a + n + total b;
fun mirror (Node (a, n, b)) = Node (mirror b, n, mirror a) | mirror x = x;

val log: int list Unsynchronized.ref = Unsynchronized.ref [];
fun t (k: int) x = (Unsynchronized.change log (cons k); x);
fun u n = (Unsynchronized.change log (cons ~1); n + 1);
fun three a b c = (a: int) - b * c;
fun add2 a b = (a: int) + b;
(*Poly/ML 5.9.1 stops with an internal error if the result of a bit operation is negative and needs one more digit than its arguments*)
fun small n = n mod 1152921504606846976 - 576460752303423488;
(*and Word.fromInt ~2147483648 has one bit too many there, until it is stored somewhere*)
fun word n = Word.fromInt (n mod 2147483648);
val sv = Synchronized.var "sv" 5;

fun show_real x = Real.toString x;
fun show_il l = "[" ^ commas (map string_of_int l) ^ "]";
fun show_io NONE = "NONE" | show_io (SOME n) = "SOME " ^ string_of_int n;
fun show_pair (a, b) = "(" ^ string_of_int a ^ "," ^ string_of_int b ^ ")";
fun show_tree Leaf = "Leaf"
  | show_tree (Num n) = "Num " ^ string_of_int n
  | show_tree (Node (a, n, b)) = "Node(" ^ show_tree a ^ "," ^ string_of_int n ^ "," ^ show_tree b ^ ")";
fun show_vec v = show_il (Vector.foldr (op ::) [] v);
fun show_log l =
  if length l > 60 then
    commas (map string_of_int (take 60 l)) ^ " and " ^ string_of_int (length l - 60) ^ " more, sum " ^
      string_of_int (fold (fn x => fn y => (x + 31 * y) mod 1000003) l 0)
  else commas (map string_of_int l);

fun snapshot () = rev (! log);
fun reset () = (log := []; Synchronized.change sv (K 5));
fun shorten s = if size s > 1500 then String.substring (s, 0, 1500) ^ "... " ^ string_of_int (size s) else s;

fun start name loaded = ! write (name ^ ".loaded: " ^ show_log loaded ^ "\n");
fun test (reset_state, after, text) (name, f) =
  let
    val _ = reset_state ();
    val _ = reset ();
    val res = f () handle exn => "raised " ^
      (case text exn of
        SOME s => s
      | NONE => (case exn of Fail s => "Fail " ^ String.toString s | ERROR s => "ERROR " ^ String.toString s | _ => General.exnName exn));
  in ! write (name ^ ": " ^ shorten res ^ " [" ^ show_log (snapshot ()) ^ "]" ^ after () ^ "\n") end;


(* shapes.ML *)

datatype 'a box = Nobox | Box of 'a | Pair of 'a * 'a | Boxes of 'a box list;
datatype ('a, 'b) two = One of 'a | Other of 'b | Both of 'a * 'b | Swap of ('b, 'a) two;

fun show_string s = "\"" ^ String.toString s ^ "\"";
fun show_char c = "#" ^ Char.toString c;
fun show_unit () = "()";
fun show_box f Nobox = "Nobox"
  | show_box f (Box x) = "Box " ^ f x
  | show_box f (Pair (x, y)) = "Pair " ^ f x ^ f y
  | show_box f (Boxes l) = "Boxes " ^ commas (map (show_box f) l);
fun show_two (f: 'a -> string) (g: 'b -> string) (One x) = "One " ^ f x
  | show_two f g (Other y) = "Other " ^ g y
  | show_two f g (Both (x, y)) = "Both " ^ f x ^ g y
  | show_two f g (Swap (One y)) = "Swap One " ^ g y
  | show_two f g (Swap (Other x)) = "Swap Other " ^ f x
  | show_two f g (Swap (Both (y, x))) = "Swap Both " ^ g y ^ f x
  | show_two f g (Swap (Swap z)) = "Swap Swap " ^ show_two f g z;

val said = Unsynchronized.ref "";
fun say s = said := ! said ^ s;
fun out k l = "case " ^ string_of_int k ^ ": " ^ space_implode " / " l;
fun check (name, f) =
  let
    val _ = said := "";
    val res = f () handle exn => "raised " ^ (case exn of Fail s => "Fail " ^ s | _ => General.exnName exn);
  in ! write (name ^ ": " ^ ! said ^ shorten res ^ "\n") end;

end;
