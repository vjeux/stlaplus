---- MODULE SymmetryNarrow ----
(* Up to symmetry, q and z are one of a few: a row has the place of the value in a list. The first states only have places at the beginning of it, but a permutation can put any other one there. So there have to be bits for all of them, also when rows
   are made narrow on purpose: this model only shows that with -Dstla.compile.narrow=1. *)
EXTENDS Integers, Sequences, TLC
CONSTANTS a, b, c, NIL
VARIABLES q, z, n
Node == {a, b, c}
Init == q = NIL /\ z = [x \in Node |-> NIL] /\ n = 0
Next == n < 5 /\ n' = n + 1 /\ \E x \in Node, k \in 1..12 : (x = a \/ k > n) /\ q' = <<x, k>> /\ z' = [z EXCEPT ![x] = IF k % 3 = 0 THEN <<x, k>> ELSE @]
Sym == Permutations(Node)
====
