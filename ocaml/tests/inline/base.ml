(* Stands for the library base: what the tests call. *)

let compare_int (a : int) b = compare a b
let compare_string (a : string) b = compare a b
let rec compare_list f a b = match a, b with [], [] -> 0 | [], _ -> -1 | _, [] -> 1 | x :: a, y :: b -> ( match f x y with 0 -> compare_list f a b | n -> n)
