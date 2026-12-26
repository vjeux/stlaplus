---- MODULE SetsInSetsError ----
(* The members of s are sets of numbers, so TLC can not compare "x" with them, but {"x"} with those that have another number of members. *)
EXTENDS Integers
VARIABLES n, s, t
Init == n = 0 /\ s = {{1, 2}, {3}} /\ t = 0
Next == n < 60 /\ n' = n + 1 /\ s' = (IF n % 3 = 0 THEN s \cup {{n % 9, 11}} ELSE s \ {{n % 7}}) /\ t' = (IF n < 50 THEN n % 3 ELSE IF "x" \in s THEN 1 ELSE 2)
====
