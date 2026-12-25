(* Stands for the library ppx_assert: what [%test_eq: ...] calls. *)

module Runtime = struct
  let test_eq ~pos ~sexpifier ~comparator ~here:(_ : Lexing.position list) ?message:(_ : string option) ?equal:(_ : ('a -> 'a -> bool) option) a b =
    if comparator a b <> 0 then begin
      let rec show = function Sexplib0.Sexp.Atom s -> Printf.sprintf "%S" s | List l -> "(" ^ String.concat " " (List.map show l) ^ ")" in
      failwith (Printf.sprintf "%s: %s is not %s" pos (show (sexpifier a)) (show (sexpifier b)))
    end
end
