---- MODULE ViewForms ----
(* A view leaves t and u out. s has a list of values, m is a number of a value from the start, because its members can be records with sets of any size. Two states that only differ in t or u are one state, and TLC goes on from the one that it has found first. *)
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, s, m, t, u
Init == n = 0 /\ s = "a" /\ m = {} /\ t = <<1, "x">> /\ u = {{1}}
Next == /\ n < 40 /\ n' = n + 1
        /\ s' = (IF n % 3 = 0 THEN <<n % 2>> ELSE IF n % 3 = 1 THEN "a" ELSE {n % 5})
        /\ \E k \in 1..3 : /\ m' = (IF Cardinality(m) > 4 THEN {} ELSE m \cup {[type |-> "m", of |-> n % 7, to |-> {j \in 1..12 : (j * n) % (k + 2) = 1}]})
                           /\ t' = <<k, IF k = 1 THEN "x" ELSE "y">> /\ u' = {{k, n % 9, 20 + (n % 40)}, {n % 6}}
        /\ (n % 5 = 0 => PrintT(<<n, s, m, t, u>>))
View == <<s, m>>
====
