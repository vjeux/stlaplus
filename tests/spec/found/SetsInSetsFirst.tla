---- MODULE SetsInSetsFirst ----
(* 1..2 and {1, 2} are equal, and TLC keeps the one that comes first when it goes through the set of sets in its order. The new member is written last here, but has fewer members, so it comes first. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, s, t
Init == n = 0 /\ s = {{1, 20, 21}, {2, 21}} /\ t = {}
Next == /\ n < 60 /\ n' = n + 1 /\ s' = (IF Cardinality(s) > 3 THEN {{1, 20, 21}, {n % 5, 22}} ELSE s \cup {{n % 4, 20, 21}})
        /\ t' = {IF Cardinality(x) = 1 THEN 1..2 ELSE IF Cardinality(x) = 2 THEN {1, 2} ELSE {n % 3} : x \in s \cup {{n % 5}}}
        /\ (n % 7 = 0 => PrintT(<<n, s, t, {IF Cardinality(x) = 2 THEN 1..2 ELSE {1, 2} : x \in (s \ {{2, 21}}) \cup {{n % 5, 24}}}>>))
====
