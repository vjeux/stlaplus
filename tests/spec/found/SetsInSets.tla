---- MODULE SetsInSets ----
(* A set of sets gets one more and one less. TLC prints it in its own order: sets with fewer members first, and then the one with the lowest member that only one of them has. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, s, t
U == 1..9
Init == n = 0 /\ s = {{1, 2}, {3}, {4, 5, 6}} /\ t = 0
Next == /\ n < 4 /\ n' = n + 1
        /\ \/ \E x \in U : s' = s \cup {{x, (x % 9) + 1}} /\ t' = x
           \/ \E x \in s : s' = s \ {x} /\ t' = Cardinality(x)
        /\ (n = 3 => PrintT(<<s, Cardinality(s), UNION s, {1, 2} \in s, {x \in s : 1 \in x}, CHOOSE x \in s : TRUE>>))
====
