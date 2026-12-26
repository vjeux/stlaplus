---- MODULE SymmetryForms ----
(* Up to symmetry. own is one of a, b, c and NIL, and last is a pair of a node and a number, or NIL: the analysis finds a short list of values for each of them. But a permutation moves the values in such a list, so with SYMMETRY their
   places must not stand in a row: states would be taken for others. *)
EXTENDS Integers, FiniteSets, TLC
CONSTANTS a, b, c, NIL
VARIABLES n, own, last, seen
Node == {a, b, c}
Init == n = 0 /\ own = NIL /\ last = NIL /\ seen = {}
Next == /\ n < 5 /\ n' = n + 1
        /\ \E x \in Node : /\ own' = (IF own = x THEN NIL ELSE x)
                           /\ last' = (IF n % 2 = 0 THEN <<x, n>> ELSE IF last = NIL THEN <<x, 7>> ELSE NIL)
                           /\ seen' = (IF own \in Node THEN seen \cup {own} ELSE seen)
Inv == n < 5 \/ Cardinality(seen) < 3
Sym == Permutations(Node)
====
