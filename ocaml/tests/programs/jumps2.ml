(* Calls that are the last thing a function does. OCaml jumps then, so these loops need no stack, however long they are. In each of
   them functions call each other in another way, and all of them can raise. *)

let rounds = 100_000_000
let o = Sys.opaque_identity
exception Stop of int
let check n = if n < 0 then raise (Stop n)

(* Known functions: in the branches of if and match, behind let and a sequence, and in a handler. *)
let rec a1 n x = if n = 0 then x else b1 (n - 1) (x + 1)
and b1 n x = check n; if n land 1 = 0 then a1 n x else let y = x + 1 in a1 n (y - 1)
let rec a2 n x = match n land 3 with 0 -> if n = 0 then x else b2 (n - 1) (x + 1) | 1 -> b2 (n - 1) (x + 1) | _ -> check n; b2 (n - 1) (x + 1)
and b2 n x = match x with -5 -> raise Exit | _ -> a2 n x
let rec a3 n x = if n = 0 then x else match check (if n land 1 = 0 then -1 else 0) with () -> b3 (n - 1) (x + 1) | exception Stop _ -> b3 (n - 1) (x + 1)
and b3 n x = try check (-n - 1); 0 with Stop _ -> a3 n x

(* Results of other kinds. *)
let rec u1 n r = if n = 0 then r := 7 else u2 (n - 1) r
and u2 n r = check n; if n land 1 = 0 then u1 n r else (incr r; u1 n r)
let rec t1 n = if n = 0 then true else t2 (n - 1)
and t2 n = check n; n = 0 || t1 n
let rec f1 n x = if n = 0 then x else f2 (n - 1) (x +. 1.)
and f2 n x = check n; if n land 1 = 0 then f1 n x else f1 n (x +. 0.)

(* Functions that are values: one gets the other, they are in a record, in a list, or in a reference. *)
let step k n = check n; k (n - 1)
let rec c1 n = if n = 0 then 0 else (o step) (o c1) n
let c2 = ref (fun (_ : int) -> ())
let () = c2 := fun n -> check n; if n > 0 then !c2 (n - 1)
type t = { go : t -> int -> bool }
let c3 = { go = (fun t n -> check n; n = 0 || t.go t (n - 1)) }
let c4 l n = let rec next i n = check n; if n = 0 then i else (List.nth l i) (next ((i + 1) mod 3)) (n - 1) in next 0 n
let c5 n = let rec k x n = check n; if n = 0 then x else (o k) (x +. 1.) (n - 1) in k 0. n

(* What comes after it, as a function. *)
let rec p1 n k = check n; if n = 0 then k 5 else if n land 1 = 0 then p1 (n - 1) k else p1 (n - 1) (o k)

(* Too few and too many arguments. *)
let add3 k a b = check a; if a = 0 then b else (o k) (a - 1) (b + 1)
let rec d1 a b = (o add3) d1 a b
let rec d2 n = check n; if n = 0 then fun x -> x else fun x -> d2 (n - 1) (x + 1)

(* Methods, functors, and an exception as the way out. *)
class c = object (self) method go n x = check n; if n = 0 then x else self#back (n - 1) (x + 1) method back n x = if n land 1 = 0 then self#go n x else self#go n (x + 0) end
module F (X : sig val go : int -> int -> int end) = struct let go n x = check n; if n = 0 then x else X.go (n - 1) (x + 1) end
module rec A : sig val go : int -> int -> int end = F (B)
and B : sig val go : int -> int -> int end = F (A)
let rec e1 n = if n = 0 then raise (Stop 3) else e2 (n - 1)
and e2 n = if n land 1 = 0 then e1 n else (o e1) n

(* Closures, lists and texts that are made on the way, and a type that says what comes. *)
let rec g1 n l = check n; if n = 0 then List.length l else if n mod 5 = 0 then g2 (n - 1) [ n; n + 1; n + 2 ] (fun x -> x + n) else g2 (n - 1) l succ
and g2 n l f = match l with [] -> g1 n [ f 1 ] | [ _ ] -> g1 n (f 2 :: l) | _ -> if String.equal (if n land 1 = 0 then "a" else "b") "c" then 0 else g1 n (List.tl l)
type _ kind = Number : int kind | Truth : bool kind
let rec w1 : type a. a kind -> int -> a = fun k n -> match k with Number -> w2 n | Truth -> check n; n = 0 || w1 k (n - 1)
and w2 : int -> int = fun n -> check n; if n = 0 then 9 else w1 Number (n - 1)

let () =
  let p s x = Printf.printf "%s: %d\n%!" s x in
  let b x = Bool.to_int x in
  p "if" (a1 rounds 0); p "match" (a2 rounds 0); p "handlers" (a3 (rounds / 10) 0);
  let r = ref 0 in u1 rounds r; p "unit" !r;
  p "bool" (b (t1 rounds)); p "float" (int_of_float (f1 rounds 0.));
  p "values" (c1 rounds); !c2 rounds; p "record" (b (c3.go c3 rounds)); p "list" (c4 [ (fun k n -> k n); (fun k n -> check n; k n); (fun k n -> if n land 1 = 0 then k n else k n) ] rounds);
  p "float value" (int_of_float (c5 (rounds / 10))); p "what comes after" (p1 rounds (fun x -> x + 1));
  p "too few" (d1 rounds 0); p "too many" (d2 (rounds / 10) 0);
  p "methods" ((new c)#go rounds 0); p "functors" (A.go rounds 0); p "exception" (try e1 rounds with Stop n -> n);
  p "blocks" (g1 rounds []); p "kinds" (w1 Number rounds); p "kinds" (b (w1 Truth rounds))
