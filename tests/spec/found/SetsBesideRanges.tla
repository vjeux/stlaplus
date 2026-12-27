---- MODULE SetsBesideRanges ----
(* Sets of sets as values: some members are intervals, some have model values beside numbers. To compare {1, 2} with 1000..1001 the code needs the number 1000 as a value, and it may be the first time that somebody needs it: it comes into the store while the result of \ is made.
   And intervals are members: each of them is a value of its own, with a list of its members only where somebody compares them. *)
EXTENDS Integers, FiniteSets, Sequences
CONSTANTS m, w
VARIABLES s, n, h
R(k) == (1000 + 10 * k)..(1001 + 10 * k)
Init == s = {} /\ n = 0 /\ h = 0
Next == /\ n < 400 /\ n' = n + 1
        /\ s' = (IF n % 7 = 0 THEN {{1, 2}, {n, n + 1}} ELSE IF Cardinality(s) > 9 THEN {{1, 2}, {3, n}} ELSE (s \cup {{n, 0 - n}, {n, m}}) \ {{n - 3, 3 - n}})
        /\ h' = Cardinality(s \ {R(n), {1, 2}}) + 100 * Cardinality(s \cap {R(n + 1000), {1, 2}, {n - 1, 1 - n}}) + 10000 * Cardinality(UNION s)
Inv == h >= 0 /\ (s \ {R(n + 2000)}) \cup {} = s
====
