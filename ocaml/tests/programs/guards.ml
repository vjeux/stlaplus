[@@@warning "-12-52-57"]
(* A guard runs once for each case whose pattern fits, also when more than one of its alternatives does. *)

let g n = print_string ("guard " ^ string_of_int n ^ "; "); n = 0
let f1 a b = match a, b with (1, _) | (_, 2) when g 1 -> 1 | _ -> 2
let f2 = function (1, _) | (_, 2) when g 2 -> 1 | _ -> 2
let f3 a = match a with (1, _) | (_, 2) when g 3 -> 1 | _ -> 2
let f4 a = match a with 1 | 2 | 1 when g 4 -> 1 | _ -> 2
let f5 a b = match a, b with (1, _) | (_, 2) when g 5 -> print_string "x"; 1 | _ -> 2
let f6 a b = match a, b with (1, x) | (x, 2) when g (x + 6) -> x | _ -> 2
let f7 = function (1, _) | (_, 2) when g 7 -> print_string "x"; 1 | (_, 2) when g 70 -> 3 | _ -> 2
let f8 a = match a with (Some 1, _) | (_, Some 2) when g 8 -> 1 | (Some _, _) -> 5 | _ -> 2
let f9 a = try raise a with (Failure "a" | Failure _) when g 9 -> 1 | _ -> 2
let f10 a b c = match a, b, c with (1, _, _) | (_, 2, _) | (_, _, 3) when g 10 -> 1 | _ -> 2
let f11 = function ((1 | 2), _) | (_, (2 | 1)) when g 11 -> 1 | _ -> 2
let f12 a (b : int) = match a, b with ((1, _) | (_, 2)), 5 when g 12 -> 1 | _ -> 2
let f13 = function (0, 0) -> 0 | (1, _) | (_, 2) when g 13 -> 1 | _ -> 2
let f14 = function (0, 0) -> 0 | (1, _) | (_, 2) when g 14 -> print_string "x"; 1 | _ -> 2
let f15 = function (0, 0) -> 0 | (1, _) | (_, 2) -> print_string "x"; 1 | _ -> 2
let () =
  let p n x = Printf.printf "%s = %d\n" n x in
  p "f1" (f1 1 2); p "f2" (f2 (1, 2)); p "f3" (f3 (1, 2)); p "f4" (f4 1); p "f5" (f5 1 2); p "f6" (f6 1 2); p "f7" (f7 (1, 2)); p "f8" (f8 (Some 1, Some 2)); p "f9" (f9 (Failure "a"));
  p "f10" (f10 1 2 3); p "f11" (f11 (1, 2)); p "f12" (f12 (1, 2) 5); p "f13" (f13 (1, 2)); p "f14" (f14 (1, 2)); p "f15" (f15 (1, 2))
