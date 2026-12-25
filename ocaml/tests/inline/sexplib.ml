(* Stands for the library sexplib: what the tests call. *)

type t = Sexplib0.Sexp.t = Atom of string | List of t list

module Std = struct
  let sexp_of_string s = Atom s
  let sexp_of_int n = Atom (string_of_int n)
  let sexp_of_list f l = List (List.map f l)
end

module Sexp = struct
  type nonrec t = t = Atom of string | List of t list

  let equal (a : t) b = a = b

  let rec to_string = function
    | Atom s -> s
    | List l -> "(" ^ String.concat " " (List.map to_string l) ^ ")"

  let pp f x = Format.pp_print_string f (to_string x)

  (** Reads one expression. The trees in the tests have names, brackets, and comments from a semicolon to the end of the line. *)
  let of_string s =
    let n = String.length s in
    let rec skip i =
      if i < n && (s.[i] = ' ' || s.[i] = '\n' || s.[i] = '\t' || s.[i] = '\r') then skip (i + 1)
      else if i < n && s.[i] = ';' then skip (match String.index_from_opt s i '\n' with Some j -> j | None -> n)
      else i
    in
    let name c = not (List.mem c [ ' '; '\n'; '\t'; '\r'; '('; ')'; ';'; '"' ]) in
    let rec read i =
      let i = skip i in
      if i >= n then failwith "Sexp.of_string: the end is missing"
      else if s.[i] = '(' then items (i + 1) []
      else begin
        let j = ref i in
        while !j < n && name s.[!j] do incr j done;
        if !j = i then failwith (Printf.sprintf "Sexp.of_string: unexpected %C" s.[i]);
        Atom (String.sub s i (!j - i)), !j
      end
    and items i l =
      let i = skip i in
      if i < n && s.[i] = ')' then List (List.rev l), i + 1
      else
        let x, i = read i in
        items i (x :: l)
    in
    let x, i = read 0 in
    if skip i < n then failwith "Sexp.of_string: more than one expression";
    x
end
