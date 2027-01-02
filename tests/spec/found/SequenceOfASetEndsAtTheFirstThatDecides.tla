---- MODULE SequenceOfASetEndsAtTheFirstThatDecides ----
\* To look for s in SUBSET T, TLC goes through s as it was written and ends at the first member that T doesn't have: it fails at the one with a = 4, which comes before those with a = 2. Seq(SUBSET T) does the same, and the code only saw what T says about one of them (Filled.every).
EXTENDS Integers, Sequences
VARIABLES n, s, q
T == [a : 0..1, b : 0..1] \cup [a : {4}, b : {"x"}]
Init == n = 0 /\ s = {} /\ q = FALSE
Next == n < 900 /\ n' = n + 1 /\ q' = (n > 800 /\ n % 7 = 4 /\ <<s>> \notin Seq(SUBSET T))
        /\ s' = IF n % 7 = 3 THEN [a : {4}, b : {1, 0}] \cup [a : {2}, b : {1, 0}] ELSE [a : {1, 0}, b : {n % 2}]
Con == n < 800 \/ n % 7 # 4 \/ <<s>> \notin Seq(SUBSET T)
====
