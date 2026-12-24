(* Matches on what can change: what a variable of a pattern is after a guard or the case itself has changed it, and guards that only
   look. The kinds that the translator refuses are in refused.ml. *)
type r = { mutable a : int; mutable b : int option; c : int }
type s = K of { mutable x : int; y : int } | L of int ref | M

let p n f = print_string (n ^ ": "); print_string (try string_of_int (f ()) with e -> Printexc.to_string e); print_newline ()

(* the guard changes what a variable was taken from *)
let after_guard r = match r with { a = x; _ } when (r.a <- 6; true) -> (x * 10) + r.a | _ -> 0
let guard_reads r = match r with { a = x; _ } when (r.a <- x + 1; r.a > x) -> (x * 100) + r.a | _ -> 0
let in_a_block r = match r with { b = Some x; _ } when (r.b <- None; r.b = None) -> x | _ -> 0
let of_array a = match a with [| x; y |] when (a.(0) <- 50; a.(1) <- 60; x < y) -> (x * 1000) + (y * 100) + a.(0) | _ -> 0
let of_ref r = match r with { contents = x } when (incr r; !r = x + 1) -> x | _ -> -1
let of_constructor s = match s with K { x; y } when (match s with K k -> k.x <- 9; true | _ -> false) -> (x * 10) + y | _ -> 0

(* the case changes it *)
let in_case r = match r with { a = x; b = Some y; _ } -> r.a <- 0; r.b <- None; (x * 10) + y | _ -> 0
let in_function r = match r with { contents = x } -> let f () = x in r := 50; f () + !r
let named r = match r with { a = x; _ } as q -> r.a <- 7; (x * 10) + q.a
let let_ r = let { a = x; b; _ } = r in r.a <- 4; r.b <- None; x + Option.value ~default:100 b
let parameter { contents = x } r = r := 8; x
let handler r f = try f () with Failure _ when (r := 3; false) -> 1 | Failure m -> (!r * 10) + String.length m

(* a guard that only looks, and a later case that looks again *)
let quiet r n = match r with { contents = 1 } when n > 2 -> 10 | { contents = 2 } -> 20 | { contents = 1 } -> 30 | { contents = x } -> x
let quiet2 r n = match r with { a = 1; b = Some x; _ } when x > n -> 1 | { a = 1; b = None; _ } -> 2 | { a; b = Some x; _ } when a = x -> 3 | { a; _ } -> a * 100
let quiet3 s n = match s with K { x = 1; y } when y > n -> y | K { x; _ } -> x + 40 | L { contents = 3 } when n = 0 -> 3 | L { contents = z } -> z + 70 | M -> 0
let quiet4 a n = match a with [| 1; _ |] when n > 0 -> 1 | [| x; 5 |] -> x + 10 | [| _; y |] -> y | _ -> 0

(* a guard that changes something, and later cases that do not look at what can change *)
let blind r n = match r, n with { contents = 1 }, 1 when (r := 2; false) -> 1 | _, 1 -> !r | _, k -> k

let rc a b = { a; b; c = 0 }

let () =
  p "after_guard" (fun () -> after_guard (rc 1 None)); p "guard_reads" (fun () -> guard_reads (rc 3 None)); p "in_a_block" (fun () -> in_a_block (rc 1 (Some 5)));
  p "of_array" (fun () -> of_array [| 1; 2 |]); p "of_ref" (fun () -> of_ref (ref 4)); p "of_constructor" (fun () -> of_constructor (K { x = 1; y = 2 }));
  p "in_case" (fun () -> in_case (rc 1 (Some 3))); p "in_function" (fun () -> in_function (ref 2)); p "named" (fun () -> named (rc 1 None)); p "let_" (fun () -> let_ (rc 1 (Some 3)));
  p "parameter" (fun () -> let r = ref 5 in parameter r r); p "handler" (fun () -> handler (ref 1) (fun () -> failwith "abc"));
  List.iter (fun n -> List.iter (fun x -> p "quiet" (fun () -> quiet (ref x) n)) [ 1; 2; 5 ]) [ 0; 3 ];
  List.iter (fun (a, b) -> p "quiet2" (fun () -> quiet2 (rc a b) 4)) [ 1, Some 5; 1, Some 4; 1, Some 1; 1, None; 3, Some 3; 3, None ];
  List.iter (fun s -> p "quiet3" (fun () -> quiet3 s 1); p "quiet3" (fun () -> quiet3 s 0)) [ K { x = 1; y = 1 }; K { x = 2; y = 9 }; L (ref 3); L (ref 1); M ];
  List.iter (fun a -> p "quiet4" (fun () -> quiet4 a 0); p "quiet4" (fun () -> quiet4 a 1)) [ [| 1; 5 |]; [| 1; 2 |]; [| 3; 5 |]; [| 1 |] ];
  List.iter (fun (x, n) -> p "blind" (fun () -> blind (ref x) n)) [ 1, 1; 4, 1; 1, 7 ]
