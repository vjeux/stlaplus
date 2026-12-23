(* Texts of Blood constants. *)

(** A string literal. Only for texts that Blood can write: printable ASCII, tabs and newlines, and valid UTF-8. *)
let quote s =
  let b = Buffer.create (String.length s + 2) in
  Buffer.add_char b '"';
  String.iter
    (function
      | '"' -> Buffer.add_string b "\\\""
      | '\\' -> Buffer.add_string b "\\\\"
      | '\n' -> Buffer.add_string b "\\n"
      | '\t' -> Buffer.add_string b "\\t"
      | '\r' -> Buffer.add_string b "\\r"
      | '$' -> Buffer.add_string b "$$"
      | c -> Buffer.add_char b c)
    s;
  Buffer.add_char b '"';
  Buffer.contents b

(** Splits a text at a word, such as [sp]. *)
let split_word w s =
  let n = String.length s and m = String.length w in
  let word c = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || (c >= '0' && c <= '9') || c = '_' in
  let rec go i j acc =
    if j + m > n then List.rev (String.sub s i (n - i) :: acc)
    else if String.sub s j m = w && (j = 0 || not (word s.[j - 1])) && (j + m = n || not (word s.[j + m])) then go (j + m) (j + m) (String.sub s i (j - i) :: acc)
    else go i (j + 1) acc
  in
  go 0 0 []

(** Leaves out every occurrence of some texts. *)
let without l s =
  let starts i t = i + String.length t <= String.length s && String.sub s i (String.length t) = t in
  let b = Buffer.create (String.length s) in
  let rec go i =
    if i < String.length s then
      match List.find_opt (starts i) l with
      | Some t when i = 0 || not (let c = s.[i - 1] in (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z') || c = '_' || c = '.') -> go (i + String.length t)
      | _ -> Buffer.add_char b s.[i]; go (i + 1)
  in
  go 0;
  Buffer.contents b
