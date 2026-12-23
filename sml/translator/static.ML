(*  Title:      static.ML

Constants that lie in the heap from the start: strings, large integers, places in the source.
*)

structure Static =
struct

(* the first one gets number 0 *)

val strings = Unsynchronized.ref (Symtab.empty: (string * int) Symtab.table);
val locations = Unsynchronized.ref (Symtab.empty: (string * int * Dump.loc) Symtab.table);
val ints = Unsynchronized.ref (Symtab.empty: (string * int * int) Symtab.table);

fun name_of prefix s =
  let
    fun hex c = StringCvt.padLeft #"0" 2 (Int.fmt StringCvt.HEX (Char.ord c));
    val words = String.tokens (not o Char.isAlphaNum) s |> filter (forall_string (fn s => ord s < 128));
    val text = space_implode "_" words;
    val short = if size text <= 32 then text else String.substring (text, 0, 32);
    val body =
      if short <> "" then short
      else if s = "" then "empty"
      else String.concat (map hex (take 6 (String.explode s)));
  in Elab.unique (prefix ^ body) end;

fun string s =
  (case Symtab.lookup (! strings) s of
    SOME (n, _) => n
  | NONE =>
      let
        val n = name_of "S_" s;
        val _ = Unsynchronized.change strings (Symtab.update (s, (n, Symtab.size (! strings))));
      in n end);

fun location (l: Dump.loc) =
  let val key = space_implode ":" (#file l :: map string_of_int [#l1 l, #p1 l, #l2 l, #p2 l]) in
    (case Symtab.lookup (! locations) key of
      SOME (n, _, _) => n
    | NONE =>
        let
          val base = Program.base_name (Program.file_name (#file l));
          val stem = String.translate (fn c => if Char.isAlphaNum c then String.str c else "_") (perhaps (try (unsuffix ".ML")) base);
          val n = Elab.unique ("L_" ^ stem ^ "_" ^ string_of_int (#l1 l));
          val _ = Unsynchronized.change locations (Symtab.update (key, (n, Symtab.size (! locations), l)));
          val _ = string (#file l);
        in n end)
  end;

fun small n = n >= ~1073741824 andalso n <= 1073741823;
fun signed n = if n < 0 then "-" ^ string_of_int (~ n) else string_of_int n;

(*A constant as an expression.*)
fun int n =
  if small n then "num(" ^ signed n ^ ")"
  else
    let val key = string_of_int n in
      (case Symtab.lookup (! ints) key of
        SOME (m, _, _) => m
      | NONE =>
          let
            val m = Elab.unique ("N_" ^ String.translate (fn #"~" => "m" | c => String.str c) key);
            val _ = Unsynchronized.change ints (Symtab.update (key, (m, Symtab.size (! ints), n)));
          in m end)
    end;

end;
