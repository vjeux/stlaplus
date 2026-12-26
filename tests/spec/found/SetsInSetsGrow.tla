---- MODULE SetsInSetsGrow ----
(* Sets of sets that get larger than a row has room for: then they need another form, and no member may be lost. s grows beyond every row, t starts again. *)
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, s, t
Init == n = 0 /\ s = {} /\ t = {}
Next == /\ n < 500 /\ n' = n + 1 /\ s' = (IF n % 20 = 7 THEN s \cup {{n % 9, (n * 7) % 11, (n * 5) % 13}} ELSE s) /\ t' = (IF Cardinality(t) > 5 THEN {} ELSE t \cup {{n % 5, n % 7}})
        /\ (n % 50 = 0 => PrintT(<<n, s, t, Cardinality(s), UNION s>>))
====
