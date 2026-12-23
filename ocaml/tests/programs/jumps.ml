(* Calls that are jumps in OCaml, names for primitives, and functions that wait for arguments. *)

(* The right side of an operator is the last thing that these do: a long list needs no stack. *)
let rec some p = function [] -> false | x :: l -> p x || some p l
let rec all p = function [] -> true | x :: l -> p x && all p l
let rec mixed n l = match l with [] -> n = 0 | x :: l -> (x > 0 && n > 0 && mixed (n - 1) l) || (x < 0 && mixed n l)
let rec even n = n = 0 || odd (n - 1)
and odd n = n <> 0 && even (n - 1)
let rec find_from i s c = i < String.length s && (s.[i] = c || find_from (i + 1) s c)
let rec last ok = function [] -> ok | [ x ] -> ok && x | x :: l -> last (ok && x) l

(* Other names for primitives, also at other types. *)
let ( =%= ) = ( = )
let same_int : int -> int -> bool = ( = )
let order = compare
let order_float : float -> float -> int = compare
let plus = ( + )
let plus_float = ( +. )
let size = String.length
let get = Array.get
let first = fst
let pair_up = fun a b -> a, b
let ref_to = ref

(* Functions that wait for the rest of their arguments. *)
let three ?(a = 1) ~b c = Printf.sprintf "%d %d %d" a b c
let with_b = three ~b:2
let with_a = three ~a:7
let list_to = String.concat ", "

(* Numbers with a fraction go into a block when a function takes them along. *)
let scaled f g names = List.map (fun (n, x) -> Printf.sprintf "%s=%.2f" (n ^ String.concat "" names) ((x *. f) +. g))

let () =
  let l = List.init 3_000_000 (fun i -> i) in
  Printf.printf "%b %b %b\n" (some (fun x -> x = 2_999_999) l) (some (fun x -> x < 0) l) (all (fun x -> x >= 0) l);
  Printf.printf "%b %b\n" (mixed 1_000_000 (List.init 2_000_000 (fun i -> if i mod 2 = 0 then i + 1 else -i))) (mixed 3 [ 1; -1; 2 ]);
  Printf.printf "%b %b\n" (even 100_001) (odd 100_001);
  Printf.printf "%b %b\n" (find_from 0 (String.make 5_000_000 'a' ^ "b") 'b') (find_from 0 (String.make 5_000_000 'a') 'b');
  Printf.printf "%b %b\n" (last true (List.map (fun _ -> true) l)) (last true [ true; false; true ]);
  Printf.printf "%b %b %b\n" ([ 1; 2 ] =%= [ 1; 2 ]) ("a" =%= "b") (same_int 3 3);
  Printf.printf "%b %b\n" (List.exists (( =%= ) "x") [ "y"; "x" ]) (List.exists (same_int 4) [ 1; 2 ]);
  Printf.printf "%d %d %d\n" (order "b" "a") (order (1, 2) (1, 3)) (order_float nan 1.);
  Printf.printf "%d %.1f %d %d %d\n" (plus 3 4) (plus_float 1.5 2.) (size "four") (get [| 5; 6 |] 1) (first (8, 9));
  Printf.printf "%s\n" (list_to (List.map string_of_int (List.map (plus 10) [ 1; 2; 3 ])));
  Printf.printf "%s\n" (list_to (List.map (fun (a, b) -> Printf.sprintf "%d%c" a b) (List.map2 pair_up [ 1; 2 ] [ 'x'; 'y' ])));
  let r = ref_to 5 in
  incr r;
  Printf.printf "%d %b %b\n" !r (( =%= ) == ( =%= )) (try ( =%= ) (fun x -> x) (fun x -> x + 1) with Invalid_argument s -> s = "compare: functional value");
  Printf.printf "%s | %s | %s\n" (with_b 3) (with_a ~b:5 6) (three ~b:8 9);
  let words = ref 0 in
  for i = 1 to 2000 do
    let names = List.init 5 (fun k -> string_of_int (i + k)) in
    let f = float_of_int i /. 7. in
    let s = scaled f (f /. 3.) names (List.init 7 (fun k -> "n" ^ string_of_int k, float_of_int (k * i))) in
    words := !words + String.length (String.concat " " s);
    if i mod 500 = 0 then print_endline (List.hd (List.rev s))
  done;
  Printf.printf "%d\n" !words
