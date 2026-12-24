[@@@warning "-8"]
(* The place that Match_failure names when a value fits none of the cases. For a function whose only argument is a tuple the native
   compiler names the whole function, for others the parameter or the cases, for [let] the pattern, for [let*] what stands behind it. *)

let show n f = match f () with (_ : int) -> Printf.printf "%s: a value\n" n | exception Match_failure (a, b, c) -> Printf.printf "%s: %s %d %d\n" n a b c
let ( let* ) x f = f x
let ( and* ) a b = (a, b)
let t1 = function (1, 2) -> 3
let t2 (a, Some b) = a + b
let t3 = fun (a, [ b ]) -> a + b
let t4 x = function (1, y) -> x + y | (2, 3) -> 4
let t5 (Some a) = a
let t6 ?(a = 1) (Some b) = a + b
let t7 a = fun (Some b) (c, [ d ]) -> a + b + c + d
let t8 = function 1 -> 2 | 3 -> 4
let t9 a = let* Some b = a in    b + 1
let t10 a c = let* (Some b, d) = (a, c) in    b + d
let t11 a c = let* Some b = a and* [ d ] = c in   b + d
class c = object method m (Some a) : int = a method n = function (1, 2) -> 3 method o (a, Some b) = a + b end
let t12 = List.map (function (1, x) -> x)
let t13 a = let (Some b) = a in b
let t14 a = let (b, Some c) = (a, Sys.opaque_identity None) in b + c
let t15 a = let Some b, c = a in b + c
let t16 a = match a, 5 with 1, _ -> 2
let t17 a = match a with 1 -> 2
let t18 a = let f (1, b) = b in f a
let t19 a = let f = function (1, b) -> b | (2, (3 | 4)) -> 5 in f a
let t20 a = let f = function (1, b) | (b, 1) -> b in f a
let t21 a = let f = function (1, 2) | (2, 1) -> 7 in f a
let t22 a c = let* (1, d) = (a, c) in   d
let t23 a = let f = function (1, _) as x -> fst x in f a
let t24 a = let f = function ((1, _) : int * int) -> 7 in f a
let () =
  show "t20" (fun () -> t20 (3, 3)); show "t21" (fun () -> t21 (3, 3)); show "t22" (fun () -> t22 3 3); show "t23" (fun () -> t23 (3, 3)); show "t24" (fun () -> t24 (3, 3));
  show "t1" (fun () -> t1 (2, 2)); show "t2" (fun () -> t2 (1, None)); show "t3" (fun () -> t3 (1, [])); show "t4" (fun () -> t4 1 (3, 3));
  show "t5" (fun () -> t5 None); show "t6" (fun () -> t6 None); show "t6" (fun () -> t6 ~a:2 None); show "t7" (fun () -> t7 1 None (1, [])); show "t7" (fun () -> t7 1 (Some 1) (1, []));
  show "t8" (fun () -> t8 2); show "t9" (fun () -> t9 None); show "t10" (fun () -> t10 None 1); show "t11" (fun () -> t11 (Some 1) []);
  show "m" (fun () -> (new c)#m None); show "n" (fun () -> (new c)#n (1, 1)); show "o" (fun () -> (new c)#o (1, None));
  show "t12" (fun () -> List.length (t12 [ (2, 2) ])); show "t13" (fun () -> t13 None); show "t14" (fun () -> t14 1); show "t15" (fun () -> t15 (None, 1));
  show "t16" (fun () -> t16 2); show "t17" (fun () -> t17 2); show "t18" (fun () -> t18 (2, 1)); show "t19" (fun () -> t19 (2, 1))
