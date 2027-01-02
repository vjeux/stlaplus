---- MODULE SkippedInitialStateInAnotherOrder ----
\* As SkippedInitialStateIsListed: no state was lost here, but the four behind q = [a |-> 2, b |-> 1] for n = 9 came in another order, which only -dump shows.
EXTENDS Integers, FiniteSets
\* compiler: -Dstla.compile.first=400
VARIABLES n, s, q, t
Init == /\ n \in 0..250
        /\ s = (([a : {3}, b : {2, 1, 1}] \cup [a : {0, 1}, b : {x % 3 : x \in 0..4}]) \cap (([b : {0, 1}, a : {x % 3 : x \in 0..4}] \ [b : {x \in 0..4 : x % 2 = 0}, a : {x \in 0..4 : x % 2 = 0}]) \cup ([b : {1, 0, 2}, a : {3}] \cup [b : {x \in 0..4 : x % 2 = 0}, a : {}])))
        /\ (q = [a |-> 0, b |-> 1] \/ \E y \in s : q = y)
        /\ (t = [b |-> 0, a |-> n % 3] \/ t \in {q} \cup s)
Next == FALSE /\ UNCHANGED <<n, s, q, t>>
Small == t \in s \/ n % 2 = 0
Inv == TRUE
====
