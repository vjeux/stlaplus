(* The end of the stack: OCaml raises an exception when it comes to it, and the program can go on. *)
[@@@warning "-a"]

let say = print_endline
let test name f = print_string (name ^ ": "); (match f () with () -> say "ended" | exception e -> say (Printexc.to_string e)); flush stdout

let hook = ref (fun x -> x)

(* Through a function that is not known. *)
let rec through n = 1 + !hook (n + 1)

(* A call of itself that can fail, and makes something. *)
let rec build n = if n < 0 then failwith "negative" else let l = build (n + 1) in string_of_int n :: l

(* Two functions, a list and a handler that does not catch it. *)
let rec even l n = match l with [] -> even [ n ] (n + 1) | x :: r -> (try 1 + odd r (n + x) with Not_found -> 0)
and odd l n = if n = min_int then raise Not_found else 1 + even (n :: l) (n + 1)

(* An object, and a tree. *)
class deeper = object (self) method go n = if n < 0 then raise Exit else 1 + self#go (n + 1) end
type tree = Leaf | Node of tree * int * tree
let rec grow n = if n < 0 then raise Exit else Node (grow (n + 1), n, Leaf)
let rec map f = function [] -> [] | x :: l -> let y = f x in y :: map f l

let () =
  hook := through;
  test "through a reference" (fun () -> ignore (through 0));
  test "again" (fun () -> ignore (through 0));
  test "itself" (fun () -> ignore (build 0));
  test "two" (fun () -> ignore (even [] 0));
  test "object" (fun () -> ignore ((new deeper)#go 0));
  test "tree" (fun () -> ignore (grow 0));
  test "caught by everything" (fun () -> try ignore (build 0) with _ -> say "caught");
  test "handler inside" (fun () -> let rec f n = try 1 + !hook n with Exit -> f (n + 1) in hook := f; ignore (f 0));
  test "long lists" (fun () -> print_int (List.length (map succ (List.init 3000000 Fun.id))); print_char ' ');
  test "after all that" (fun () -> print_int (List.fold_left ( + ) 0 (List.init 1000 Fun.id)); print_char ' ')
