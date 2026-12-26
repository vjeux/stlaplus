---- MODULE SymmetryPlaces ----
(* Up to symmetry, with values that are one of a few: in the row stands their place in a list, and a permutation puts the place of its image there. q is a sequence of them: behind its end stands 0 like the first place, and that must stay. f has
   the nodes as arguments, so its values change their places, too. fix only ever is <<a, n>>: the list has to get room for <<b, n>> and <<c, n>>. In the end, m gets a value with a character that the code does not know. Then all states go back to
   TLC, with the fingerprints of their smallest images. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
CONSTANTS a, b, c, NIL
VARIABLES n, q, f, fix, m
Node == {a, b, c}
Init == n = 0 /\ q = <<>> /\ f = [x \in Node |-> NIL] /\ fix = NIL /\ m = "m"
Next == /\ n < 5 /\ n' = n + 1
        /\ \E x \in Node, y \in Node :
             /\ q' = (IF Len(q) < 3 THEN Append(q, IF n % 2 = 0 THEN <<x, 1>> ELSE <<y, 2>>) ELSE Tail(q))
             /\ f' = [f EXCEPT ![x] = IF n % 2 = 1 THEN y ELSE <<y>>]
        /\ fix' = (IF n = 1 THEN <<a, 1>> ELSE IF n = 3 THEN <<a, 3>> ELSE fix)
        /\ m' = (IF n = 4 THEN "Ω" ELSE "m")
Sym == Permutations(Node)
Inv == n < 5 \/ Cardinality({f[x] : x \in Node}) < 4
====
