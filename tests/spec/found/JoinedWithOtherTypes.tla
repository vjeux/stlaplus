---- MODULE JoinedWithOtherTypes ----
EXTENDS Integers
\* The members of the two sets have other types, so those of the union have no common one. TLC can't compare <<2, "a">> with <<2, 1>>, and without that nobody knows whether v and w are equal (Terms.joined).
VARIABLES n, x, v, w
Init == n = 0 /\ x \in 1..2 /\ v = {1} \X {x} /\ w = {1} \X {x}
Next == /\ n < 900 /\ n' = n + 1 /\ x' = x
        /\ v' = IF n = 850 THEN v \cup ({2} \X {"a"}) ELSE v
        /\ w' = IF n = 851 THEN w \cup ({2} \X {1}) ELSE w
Inv == n < 870 \/ x = 1 \/ v # w
====
