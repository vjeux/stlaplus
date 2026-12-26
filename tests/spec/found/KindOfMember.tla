---- MODULE KindOfMember ----
(* A function over pairs that TLC works out for a question while the code runs. For pairs with the model value m it gives TRUE, else a number. The members behind such a pair became TRUE, too. *)
EXTENDS Integers, Sequences, TLC
CONSTANT m
VARIABLES n, f
Big(k) == TLCEval([p \in (1..3) \X ((1..600) \cup {m}) |-> IF p[2] = m THEN TRUE ELSE p[1] * 1000 + p[2] + k])
Init == n = 1 /\ f = TRUE
Next == /\ n' = (n % 400) + 1
        /\ \E k \in {n % 50} : f' = IF k = 0 THEN TRUE ELSE SortSeq([i \in 1..3 |-> Big(k)[<<i, 7>>]], LAMBDA a, b : FALSE)[2]
(* The number of states is the same with the mistake: only the values tell. *)
Inv == (ToString(f) = "TRUE") = (n % 50 = 1)
====
