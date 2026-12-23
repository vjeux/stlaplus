(* Stands for the library sexplib: what the tests call. *)

type t = Atom of string | List of t list

module Std = struct
  let sexp_of_string s = Atom s
  let sexp_of_int n = Atom (string_of_int n)
  let sexp_of_list f l = List (List.map f l)
end
