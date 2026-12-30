---- MODULE WrittenFunctionThatPrints ----
\* For the text of an error, the states on the way to it are made once more. That is only done if nobody can notice, but g counted as a value that is finished, and what it prints came again.
EXTENDS Integers, TLC
VARIABLES n, out
g == [i \in Nat |-> IF PrintT(<<"in", i>>) THEN i ELSE 0]
Init == n = 0 /\ out = 0
Next == n < 500 /\ n' = n + 1 /\ out' = <<g[1], IF n < 450 THEN 1 ELSE 1 \in 7>>
====
