---- MODULE UnionCompares ----
(* TLC goes through the sets of a UNION and compares each member with all that it has so far. In the last steps that is "a" with 1, and it ends with an error. *)
EXTENDS Integers, FiniteSets
CONSTANTS m, w, v
VARIABLES s, n
Init == s = {{0}} /\ n = 0
Next == n < 60 /\ n' = n + 1 /\ s' = (IF n = 50 THEN {{1}, {m, w}, {"a", m, w, v}} ELSE IF n % 9 = 0 THEN {{n}} ELSE s \cup {{n, m}, {n, m, w}})
Inv == Cardinality(UNION s) < 40
====
