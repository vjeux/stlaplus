(* Which of two parts is evaluated first, where the one changes what the other reads, or both fail. *)

let r = ref 1
let a = [| 1; 2; 3; 4 |]
type t = { mutable x : int; mutable y : int; z : float; mutable w : float }
let q = { x = 1; y = 2; z = 3.; w = 4. }
let line n = print_string (" " ^ n ^ "\n")
let show = function Failure s -> print_string s | Invalid_argument s -> print_string s | _ -> print_string "other"
let first () : int = failwith "first"
let next () = r := 3; 5
let outside = Sys.opaque_identity 5

let () =
  for i = (r := 3; 5) downto !r do print_int i done; line "down: the start changes what the end reads";
  r := 1; for i = !r downto (r := 0; -1) do print_int i done; line "down: the end changes what the start reads";
  r := 1; for i = (r := 3; 1) to !r do print_int i done; line "up: the start changes what the end reads";
  r := 1; for i = !r to (r := 0; 3) do print_int i done; line "up: the end changes what the start reads";
  r := 1; for i = next () downto !r do print_int i done; line "down: a function changes what the end reads";
  r := 1; for i = next () to !r + 4 do print_int i done; line "up: a function changes what the end reads";
  r := 9; for i = !r downto next () do print_int i done; line "down: a function changes what the start reads";
  a.(0) <- 5; for i = (a.(0) <- 2; 4) downto a.(0) do print_int i done; line "down: an array";
  (let s = ref 5 in for i = (s := 2; 4) downto !s do print_int i done); line "down: a local reference";
  (let s = ref 5 in for i = !s downto (s := 2; 4) do print_int i done); line "down: a local reference, the other way";
  (let s = ref 1 in for i = (s := 3; 2) to !s do print_int i done); line "up: a local reference";
  (try for i = first () downto a.(outside) do print_int i done with e -> show e); line "down: both fail";
  (try for i = a.(outside) downto first () do print_int i done with e -> show e); line "down: both fail, the other way";
  (try for i = first () to a.(outside) do print_int i done with e -> show e); line "up: both fail";
  (try for i = a.(outside) to first () do print_int i done with e -> show e); line "up: both fail, the other way"

let () =
  r := 1; q.x <- (r := 9; !r + 1); print_int q.x; line "a field";
  (let s = ref 3 in while (decr s; !s > 0) do print_int !s; if !s = 1 then s := 0 done); line "while";
  (let s = ref 3 in let v = { q with x = (s := 4; !s); y = !s } in print_int v.x; print_int v.y); line "a record from another";
  (let v = { q with w = (q.y <- 7; 1.) } in print_int v.y; print_int q.y); line "a record from another that changes";
  (let s = ref 3 in let v = [| !s; (s := 4; !s); !s |] in Array.iter print_int v); line "an array of values";
  (let s = ref 3 in print_int (compare (s := 4; !s) !s)); line "compare";
  (let s = ref 3 in print_int ((s := 4; !s) * 10 + !s)); line "sum";
  (let s = ref 3 in let f x y = x * 10 + y in print_int (f (s := 4; !s) !s); print_int (f !s (s := 5; !s))); line "call";
  (let s = ref 3 in print_string (string_of_int !s ^ (s := 4; "x") ^ string_of_int !s)); line "texts";
  (let s = ref 3 in let t = !s, (s := 4; !s), !s in let x, y, z = t in print_int x; print_int y; print_int z); line "a tuple";
  (let s = ref 3 in match !s, (s := 4; !s), !s with x, y, z -> print_int x; print_int y; print_int z); line "a tuple that is matched";
  (let s = ref 3 in match [ !s; (s := 4; !s); !s ] with [ x; y; z ] -> print_int x; print_int y; print_int z | _ -> ()); line "a list that is matched";
  (let s = ref (fun x -> x) in print_int (!s (s := (fun x -> x + 1); 1))); line "the function changes in the argument"
