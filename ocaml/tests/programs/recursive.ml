(* Recursive values of all kinds, in functions, at the top and in functors: in which order they are computed, and what is in them. *)
let o = Sys.opaque_identity
let say n = Printf.printf " %s" n
let t name f = Printf.printf "%s:" name; try f (); print_newline () with e -> Printf.printf " raised %s\n%!" (Printexc.to_string e)

type 'a tree = Leaf | Tree of { v : 'a; mutable next : 'a tree; call : int -> int }
type pairs = Pairs of (int * pairs) list
type floats = { x : float; y : float }
type box = Box of (int -> int) [@@unboxed]
type one = { only : int list } [@@unboxed]
exception E of int * exn list

let () =
  let n = o 3 in
  t "a function behind a let" (fun () ->
    let rec f = let x = (say "x"; o n) in fun k -> if k = 0 then x else f (k - 1) in Printf.printf " %d" (f 4));
  t "two of them" (fun () ->
    let rec f = (let x = (say "x"; o n) in fun k -> if k = 0 then x else g (k - 1)) and g = (let y = (say "y"; o (n * 2)) in fun k -> if k = 0 then y else f (k - 1)) in
    Printf.printf " %d %d" (f 4) (f 5));
  t "with two arguments" (fun () ->
    let rec f = let x = (say "x"; o n) in fun k l -> if k = 0 then x + l else f (k - 1) (l + 1) in let g = o f 2 in Printf.printf " %d %d" (g 5) (f 1 1));
  t "a function that is not complete yet, in a list" (fun () ->
    let rec f = (let l = [ f; f ] in say "f"; fun k -> if k = 0 then List.length l + n else (List.hd l) (k - 1)) in Printf.printf " %d" (f 3));
  t "a function without variables" (fun () ->
    let rec f = (say "f"; fun k -> k + 1) and l = f :: l in Printf.printf " %d" ((List.nth l 5) 3));
  t "a list of a function that comes later" (fun () ->
    let rec l = (say "l"; f :: l) and f = (say "f"; fun k -> if k = 0 then List.length [ l ] + n else (List.hd l) (k - 1)) in Printf.printf " %d" ((List.nth l 5) 3));
  t "a plain function in a list that it uses" (fun () ->
    let rec l = (say "l"; f :: l) and f k = if k = 0 then n else (List.hd l) (k - 1) in Printf.printf " %d" ((List.nth l 5) 3));
  t "another name for a function" (fun () ->
    let rec f = (let g k = if k = 0 then n else f (k - 1) in say "g"; g) in Printf.printf " %d" (f 3));
  t "another name for a list" (fun () ->
    let rec l = (let c = (say "c"; 1 :: l) in let d = c in say "d"; d) in Printf.printf " %d" (List.nth l 3));
  t "a function that waits for an argument" (fun () ->
    let g ~a ~b c = (a * 100) + (b * 10) + c in
    let rec f = (say "f"; g ~b:(o n)) and l = f :: l in Printf.printf " %d" ((List.nth l 2) ~a:1 2));
  t "in a constructor without a block" (fun () ->
    let rec b = Box (say "b"; fun k -> if k = 0 then n else match b with Box f -> f (k - 1)) in match b with Box f -> Printf.printf " %d" (f 3));
  t "in a record without a block" (fun () -> let rec l = (say "l"; 1 :: 2 :: l) and r = (say "r"; { only = 3 :: l }) in Printf.printf " %d" (List.nth r.only 4));
  t "numbers" (fun () ->
    let rec a = [| float n; 1. |] and f = (fun () -> a.(0) +. b.(1)) and b = [| 2.; float n *. 2. |] in Printf.printf " %d %d %g" (Array.length a) (Array.length b) (f ()));
  t "numbers in a record" (fun () ->
    let rec a = { x = float n; y = 2. } and f = (fun () -> a.x +. b.y) and b = { x = 1.; y = float n } in Printf.printf " %g %g %g" a.x b.y (f ()));
  t "a copy of a record of numbers" (fun () ->
    let r = o { x = 5.; y = 6. } in let rec a = { r with x = float n } and f = (fun () -> a.x +. a.y) in Printf.printf " %g" (f ()));
  t "a copy of a record" (fun () ->
    let r = Tree { v = 1; next = Leaf; call = fun k -> k } in
    match r with Leaf -> () | Tree r -> let rec a = Tree { r with v = 5; next = a } in
      (match a with Tree { next = Tree { v; _ }; _ } -> Printf.printf " %d" v | _ -> ()));
  t "an unknown value after a list of it" (fun () ->
    let rec a = (say "a"; [ b; b ]) and b = (say "b"; String.make (o 2) 'b') and c = (say "c"; [ a ]) in Printf.printf " %d %s %d" (List.length a) (String.concat "," a) (List.length c));
  t "several unknown ones" (fun () ->
    let rec a = (say "a"; [ b; c ]) and b = (say "b"; o "x" ^ "y") and c = (say "c"; o "z" ^ "w") and d = (fun () -> String.concat "" a ^ b ^ c) in Printf.printf " %s" (d ()));
  t "a choice" (fun () ->
    let rec l = (say "l"; [ f; f ]) and f = (say "f"; if o true then (let a = o 1 in fun k -> k + a) else fun k -> k) in Printf.printf " %d" ((List.nth l 1) 3));
  t "a number" (fun () -> let rec x = (say "x"; 5) and f = (fun () -> x + 1) and l = (say "l"; [ x; x ]) in Printf.printf " %d %d" (f ()) (List.length l));
  t "a constant after a block" (fun () -> let rec l = (say "l"; f :: l) and x = (say "x"; 7) and f = (fun () -> x) in Printf.printf " %d" ((List.nth l 3) ()));
  t "a constant list" (fun () -> let rec l = (say "l"; [ x ]) and x = (say "x"; [ 1; 2 ]) in Printf.printf " %d" (List.length (List.hd l)));
  t "a float" (fun () -> let rec x = (say "x"; float n) and f = (fun () -> x +. 1.) in Printf.printf " %g" (f ()));
  t "a text" (fun () -> let rec l = (say "l"; [ s ]) and s = (say "s"; "abc") and f = (fun () -> String.length s) in Printf.printf " %d %s" (f ()) (List.hd l));
  t "an empty array" (fun () -> let rec a = [||] and f = (fun () -> Array.length a) and l = (say "l"; a :: l) in Printf.printf " %d %d" (f ()) (Array.length (List.nth l 4)));
  t "an array" (fun () -> let rec a = (say "a"; [| Tree { v = b; next = Leaf; call = Fun.id }; Leaf; Leaf |]) and b = (say "b"; [ f; f ]) and f = (fun () -> Array.length a) in
    Printf.printf " %d %d" (f ()) (match a.(0) with Tree { v; _ } -> (List.nth v 1) () | Leaf -> 0));
  t "an empty list" (fun () -> let rec a = [] and f = (fun () -> List.length a) in Printf.printf " %d" (f ()));
  t "a unit" (fun () -> let rec u = say "u" and f = (fun () -> u) in f (); say "done");
  t "a bool" (fun () -> let rec b = (say "b"; o n > 2) and f = (fun () -> if b then 1 else 0) in Printf.printf " %d" (f ()));
  t "a ref" (fun () -> let rec r = ref (fun k -> if k = 0 then n else !r (k - 1)) in Printf.printf " %d" (!r 4));
  t "a ref in a list" (fun () -> let rec l = (say "l"; r :: l) and r = (say "r"; ref 5) in (List.nth l 3) := 6; Printf.printf " %d" !r);
  t "lazy values" (fun () -> let rec a = lazy (say "a"; 1 + Lazy.force b) and b = lazy (say "b"; o n) in Printf.printf " %d %d" (Lazy.force a) (Lazy.force b));
  t "a lazy value that is known" (fun () -> let rec a = lazy 5 and l = a :: l in Printf.printf " %d" (Lazy.force (List.nth l 3)));
  t "a lazy variable" (fun () -> let rec a = lazy n and l = a :: l in Printf.printf " %d" (Lazy.force (List.nth l 3)));
  t "a list and itself" (fun () -> let rec l = 1 :: 2 :: m and m = 3 :: l in Printf.printf " %d %d" (List.nth l 7) (List.nth m 4));
  t "a tuple" (fun () -> let rec p = (say "p"; (n, q)) and q = (say "q"; Pairs [ p; p ]) in Printf.printf " %d" (match snd p with Pairs (_ :: (k, Pairs l) :: _) -> k + List.length l | _ -> 0));
  t "a variant with a name" (fun () -> let rec p = `A (say "p"; q) and q = [ p; `B ] in Printf.printf " %d" (List.length (match p with `A q -> q | `B -> [])));
  t "an exception" (fun () -> let rec e = E (n, l) and l = (say "l"; [ e; Not_found ]) in Printf.printf " %d" (match e with E (k, l) -> k + List.length l | _ -> 0));
  t "an object" (fun () -> let rec l = (say "l"; [ x; x ]) and x = (say "x"; object method v = 5 end) in Printf.printf " %d" (List.nth l 1)#v);
  t "a loop" (fun () -> let rec u = (for i = 1 to 2 do Printf.printf " %d" i done) and f = (fun () -> u) in f ());
  t "raises in the middle" (fun () -> let rec a = (say "a"; [ b ]) and b = (say "b"; if o n > 0 then failwith "b" else "") in ignore (o a));
  t "a module and an exception on the way" (fun () ->
    let rec f = let module M = struct let v = (say "M"; o n) end in let exception X of int in fun k -> if k = 0 then (try raise (X M.v) with X k -> k) else f (k - 1) in Printf.printf " %d" (f 2));
  t "empty arrays" (fun () -> Printf.printf " %b %d" (o [||] = o ([||] : int array)) (Array.length (Marshal.from_string (Marshal.to_string (o ([||] : int array)) []) 0)))

(* An array of a type that is not known. *)
let any (type a) (v : a) (w : a) = let rec a = (say "a"; [| v; w; v |]) and f = (fun () -> a) and l = [ a ] in ignore (o l); f ()
let () = t "an array of anything" (fun () -> let a = any 1.5 2.5 and b = any "x" "y" and c = any 1 2 in Printf.printf " %g %s %d %d" (a.(0) +. a.(1)) b.(1) c.(1) (Array.length a))

(* The same at the top. *)
let () = Printf.printf "at the top:"
let rec tl = (say "tl"; tf :: tg :: tl)
and tf = let x = (say "tf"; o 3) in fun k -> if k = 0 then x else tg (k - 1)
and tg = let l = [ tf; tf ] in say "tg"; fun k -> if k = 0 then List.length l else (List.hd l) (k - 1)
and ts = (say "ts"; String.make (o 2) 's')
and tn = (say "tn"; [| 1.5; float (o 2) |])
and tk = (say "tk"; 4)
and tr = ref (fun () -> String.length ts + (match !tr' with None -> 0 | Some f -> f ()))
and tr' = ref (Some (fun () -> th ()))
and th () = String.length ts + tk + Array.length tn
let () = Printf.printf " %d %d %d %d %g %d\n" (tf 4) (tg 3) ((List.nth tl 7) 2) (th ()) (tn.(0) +. tn.(1)) (!tr ())

module F (X : sig val n : int end) = struct
  let rec l = (say "l"; (s, f) :: l)
  and f = let x = (say "f"; X.n) in fun k -> if k = 0 then x else g (k - 1)
  and g = let y = (say "g"; X.n * 10) in fun k -> if k = 0 then y else f (k - 1)
  and s = (say "s"; string_of_int X.n)
end
let () = Printf.printf "in a functor:"
module A = F (struct let n = 3 end)
module B = F (struct let n = 4 end)
let () = Printf.printf " %d %d %d %d %s %d\n" (A.f 2) (A.f 3) (B.f 2) (B.g 2) (fst (List.nth B.l 2)) ((snd (List.nth A.l 5)) 1)

(* While much is allocated between the parts. *)
let garbage k = say "."; for i = 1 to k do ignore (o (Array.make 200 i)) done
let () =
  t "with collections in between" (fun () ->
    let n = o 3 in
    let rec l = (garbage 3000; f :: l) and f = (let x = (garbage 3000; string_of_int n) in fun k -> if k = 0 then String.length x + n else (List.nth l 2) (k - 1))
    and a = (garbage 3000; [| float n; 2.5 |]) and s = (garbage 3000; String.make n 's') and z = lazy (Array.length a + String.length s + f 2) in
    garbage 3000; Gc.full_major ();
    Printf.printf " %d %g %d" (f 4) (a.(0) +. a.(1)) (Lazy.force z));
  Gc.full_major ();
  t "after a collection" (fun () -> Printf.printf " %d %d %d %b" (A.f 3) (tf 5) ((List.nth tl 4) 3) (o [||] = o ([||] : int array)))
