(* The provers that are parts of tlapm get their questions as tokens, not as texts. They have to be the ones that the prover would find in the text itself.

   tokens [-c] DIR

   DIR has a question in each group of files with the same name: NAME.x is the text, NAME.t the tokens and NAME.n the names, as `tlapm` writes them. The first letter behind the
   last underscore of NAME says for whom: s for Z3, z for Zenon, l for `ptl_to_trp`. NAME.r is the `rlimit` that Z3 gets in front. NAME.e says that the prover gets the text.
   `told.patch` lets tlapm write them: apply it behind the patches of this directory, build it with OCaml, and run it with TOLD_DIR=DIR on some modules.

   This program has the scanners of the three provers, written from theirs: smt2scanner.cpp in Z3, lexzen.mll in Zenon, folex.mll in `translate`. With -c it changes one byte of the
   tokens in each group first, and all of them have to be found. *)

type token = Word of string | Name of string | Text of string | Key of string | Number of string

exception Refused

let read f = In_channel.with_open_bin f In_channel.input_all
let letter c = (c >= 'a' && c <= 'z') || (c >= 'A' && c <= 'Z')
let digit c = c >= '0' && c <= '9'

(** All tokens of a text. [one i] gives the token at the place [i], if there is one, and where to go on. *)
let scan s one =
  let rec go i l = if i >= String.length s then List.rev l else match one i with Some t, j -> go j (t :: l) | None, j -> go j l in
  go 0 []

(** Where the characters from [i] on end that are of a kind. *)
let rec span s f i = if i < String.length s && f s.[i] then span s f (i + 1) else i
let line s i = span s (fun c -> c <> '\n') i

let z3 s =
  let part c = letter c || digit c || String.contains "~!@$%^&*_-+=<>.?/," c in
  scan s (fun i ->
      match s.[i] with
      | ' ' | '\n' | '\t' | '\r' -> None, i + 1
      | ';' -> None, line s i
      | '(' | ')' -> Some (Word (String.make 1 s.[i])), i + 1
      | '|' -> let j = span s (fun c -> c <> '|') (i + 1) in if j = String.length s || String.contains (String.sub s i (j - i)) '\\' then raise Refused; Some (Name (String.sub s (i + 1) (j - i - 1))), j + 1
      | c when digit c || (c = '-' && i + 1 < String.length s && digit s.[i + 1]) -> let j = span s digit (i + 1) in if j < String.length s && s.[j] = '.' then raise Refused; Some (Number (String.sub s i (j - i))), j
      | ':' -> let j = span s part (i + 1) in Some (Key (String.sub s i (j - i))), j
      | c when part c -> let j = span s part i in Some (Name (String.sub s i (j - i))), j
      | _ -> raise Refused)

let zenon_words = [| "EOF"; "("; ")"; "$goal"; "$hyp"; "-."; "/\\"; "\\/"; "=>"; "<=>"; "T."; "F."; "A."; "E."; "t."; "=" |]

let zenon s =
  let n = String.length s in
  let more c = letter c || digit c || c = '_' || c = '\'' || c = '.' in
  let at i w = i + String.length w <= n && String.sub s i (String.length w) = w in
  let hex c = digit c || (c >= 'a' && c <= 'f') || (c >= 'A' && c <= 'F') in
  let rec text i =
    if i >= n then raise Refused
    else match s.[i] with
      | '"' -> i
      | '\\' when i + 1 < n && String.contains "abfnrtv'\"\\?" s.[i + 1] -> text (i + 2)
      | '\\' when i + 3 < n && s.[i + 1] = 'x' && hex s.[i + 2] && hex s.[i + 3] -> text (i + 4)
      | '\\' | '\000' .. '\031' | '\127' .. '\255' -> raise Refused
      | _ -> text (i + 1)
  in
  scan s (fun i ->
      match s.[i] with
      | ' ' | '\t' | '\012' | '\n' | '\r' -> None, i + 1
      | '#' | ';' -> None, span s (fun c -> c <> '\n' && c <> '\r') i
      | '"' -> let j = text (i + 1) in Some (Text (String.sub s (i + 1) (j - i - 1))), j + 1
      | c when letter c || digit c || c = '_' ->
          let j = span s more i in
          let w = String.sub s i (j - i) in
          Some (if Array.mem w zenon_words && w <> "EOF" then Word w else Name w), j
      | _ -> (
          (* the longest word that stands there *)
          match List.find_opt (at i) [ "$goal"; "$hyp"; "<=>"; "=>"; "/\\"; "\\/"; "-."; "("; ")"; "=" ] with
          | Some w -> Some (Word w), i + String.length w
          | None -> raise Refused))

let ptl_words = [| "EOF"; "("; ")"; "~"; "&"; "|"; "->"; "<->"; "always"; "sometime"; "next" |]

let ptl s =
  let at i w = i + String.length w <= String.length s && String.sub s i (String.length w) = w in
  scan s (fun i ->
      match s.[i] with
      | ' ' | '\t' | '\r' | '\n' -> None, i + 1
      | ';' -> None, line s i
      | c when letter c ->
          let j = span s (fun c -> letter c || digit c || c = '_') i in
          let w = String.sub s i (j - i) in
          Some (if w = "not" then Word "~" else if List.mem w [ "always"; "sometime"; "next" ] then Word w else Name w), j
      | _ -> (
          match List.find_opt (fun (w, _) -> at i w) [ "<=>", "<->"; "<->", "<->"; "=>", "->"; "->", "->"; "(", "("; ")", ")"; "~", "~"; "&", "&"; "|", "|" ] with
          | Some (w, k) -> Some (Word k), i + String.length w
          | None -> raise Refused))

(** The numbers in a file with tokens: 7 bits in a byte, the lowest first; the 8th says that there are more. *)
let numbers s =
  let rec go i n k l = if i = String.length s then (if k > 0 then raise Refused; List.rev l) else let c = Char.code s.[i] in let n = n lor ((c land 127) lsl k) in if c > 127 then go (i + 1) n (k + 7) l else go (i + 1) 0 0 (n :: l) in
  go 0 0 0 []

(** What the prover reads out of them. *)
let told kind codes names =
  let names = Array.of_list (String.split_on_char '\000' names) in
  let pick a i = if i < Array.length a then a.(i) else raise Refused in
  List.map
    (fun n ->
      match kind with
      | 's' -> (match n land 3, n lsr 2 with 0, k -> Word (pick [| "("; ")"; "EOF" |] k) | 1, k -> Name (pick names k) | 2, k -> Number (string_of_int k) | _, k -> if k land 1 = 0 then Key (pick names (k / 2)) else Number (pick names (k / 2)))
      | 'z' -> (match n land 3, n lsr 2 with 0, k -> Word (pick zenon_words k) | 1, k -> Name (pick names k) | 2, k -> Text (pick names k) | _ -> raise Refused)
      | _ -> if n land 1 = 1 then Name (pick names (n / 2)) else Word (pick ptl_words (n / 2)))
    (numbers codes)

let show = function Word s -> s | Name s -> s | Text s -> Printf.sprintf "%S" s | Key s -> s | Number s -> s

let () =
  let change, dir = match List.tl (Array.to_list Sys.argv) with [ "-c"; d ] -> true, d | [ d ] -> false, d | _ -> prerr_endline "tokens [-c] DIR"; exit 2 in
  let names = List.filter_map (fun f -> if Filename.check_suffix f ".x" then Some (Filename.chop_suffix f ".x") else None) (List.sort compare (Array.to_list (Sys.readdir dir))) in
  let count = Hashtbl.create 10 in
  let add kind what = Hashtbl.replace count (kind, what) (1 + Option.value ~default:0 (Hashtbl.find_opt count (kind, what))) in
  let shown = ref 0 in
  List.iter
    (fun n ->
      let file e = Filename.concat dir (n ^ e) in
      let kind = n.[String.rindex n '_' + 1] in
      let kind = if digit kind then n.[String.length n - 1] else kind in
      if Sys.file_exists (file ".e") then add kind "as a text"
      else begin
        let codes = read (file ".t") in
        let codes =
          if not change then codes
          else begin
            let b = Bytes.of_string codes in
            let rec single i = if Bytes.get_uint8 b i < 128 && (i = 0 || Bytes.get_uint8 b (i - 1) < 128) then i else single (i - 1) in
            let i = single (Bytes.length b / 2) in
            Bytes.set_uint8 b i (Bytes.get_uint8 b i lxor 4);
            Bytes.to_string b
          end
        in
        let front = if Sys.file_exists (file ".r") then [ Word "("; Name "set-option"; Key ":rlimit"; Number (String.trim (read (file ".r"))); Word ")" ] else [] in
        let want = try front @ (match kind with 's' -> z3 | 'z' -> zenon | _ -> ptl) (read (file ".x")) @ [ Word "EOF" ] with Refused -> [ Text "the prover refuses this text" ] in
        let got = try told kind codes (read (file ".n")) with Refused -> [ Text "no tokens" ] in
        if want = got then add kind "the same"
        else begin
          add kind "DIFFERENT";
          if (not change) && !shown < 5 then begin
            incr shown;
            let rec at i a b = match a, b with x :: a, y :: b when x = y -> at (i + 1) a b | x :: _, y :: _ -> Printf.printf "%s, token %d: %s in the text, %s from tlapm\n" n i (show x) (show y) | _ -> Printf.printf "%s: another number of tokens\n" n in
            at 1 want got
          end
        end
      end)
    names;
  let n kind what = Option.value ~default:0 (Hashtbl.find_opt count (kind, what)) in
  List.iter (fun (k, name) -> Printf.printf "%-10s %d questions the same, %d different, %d as a text\n" name (n k "the same") (n k "DIFFERENT") (n k "as a text")) [ 's', "Z3"; 'z', "Zenon"; 'l', "ptl_to_trp" ];
  let sum what = n 's' what + n 'z' what + n 'l' what in
  exit (if sum (if change then "the same" else "DIFFERENT") = 0 && sum "the same" + sum "DIFFERENT" > 0 then 0 else 1)
