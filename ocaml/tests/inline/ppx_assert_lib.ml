(* Stands for the library ppx_assert: what [%test_eq: ...] calls. *)

type sexp = Atom of string | List of sexp list  (** as in `sexplib.ml` *)

module Runtime = struct
  let test_eq ~pos ~sexpifier ~comparator ~here:_ ?message:_ ?equal:_ a b =
    if comparator a b <> 0 then begin
      let rec show = function Atom s -> Printf.sprintf "%S" s | List l -> "(" ^ String.concat " " (List.map show l) ^ ")" in
      failwith (Printf.sprintf "%s: %s is not %s" pos (show (sexpifier a)) (show (sexpifier b)))
    end
end
