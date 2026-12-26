---- MODULE SymmetryEnds ----
(* Up to symmetry, with a sequence whose elements are one of a few, and a variable behind it: they stand in the order of their names. Behind the end of the sequence stands 0, like the first place of the list, which has a. A permutation must not move
   that: else it finds fewer permutations that leave the sequence as it is, and takes a wrong one of the images of z for the smallest. So z changes first, and many sequences begin with b, because z has a value for a already. Most states come again. m
   gets a value that the code gives back to TLC, while states are still waiting that lead to known ones: TLC has to know these by the fingerprints of their smallest images. *)
EXTENDS Integers, Sequences, TLC
CONSTANTS a, b, c, NIL
VARIABLES q, z, m
Node == {a, b, c}
Init == q = <<>> /\ z = [x \in Node |-> NIL] /\ m = "m"
Next == \/ \E x, y \in Node : z' = [z EXCEPT ![x] = IF @ = NIL THEN <<y>> ELSE NIL] /\ UNCHANGED <<q, m>>
        \/ Len(q) < 2 /\ UNCHANGED <<z, m>> /\ \E x \in Node, k \in 1..2 : z[x] = NIL /\ q' = Append(q, <<x, k>>)
        \/ q # <<>> /\ q' = Tail(q) /\ UNCHANGED <<z, m>>
        \/ Len(q) = 1 /\ (\E x, y \in Node : x # y /\ z[x] = <<x>> /\ z[y] = <<y>>) /\ m = "m" /\ m' = "Ω" /\ UNCHANGED <<q, z>>
Sym == Permutations(Node)
====
