---- MODULE AnswersForARecord ----
\* The same values with other names, or in another order.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, out
F(r) == <<(\A i \in 0..1 : \E j \in 0..1 : j >= i), DOMAIN r, r>>
S(r, q) == IF r = q THEN <<F(r), F(r)>> ELSE 0
Asked(z) == IF z > 90 THEN <<>> ELSE <<S([a |-> 1, b |-> 2], [b |-> 2, a |-> 1]), S([a |-> 1, c |-> 2], [a |-> 1, c |-> 2]), S([a |-> 2, b |-> 1], [b |-> 1, a |-> 2]), S([c |-> 1, b |-> 2], [c |-> 1, b |-> 2]), S([k \in {"a", "b"} |-> IF k = "a" THEN 1 ELSE 2], [a |-> 1, b |-> 2])>>
Init == x = 0 /\ out = <<>>
Next == x < 3 /\ x' = x + 1 /\ out' = Asked(x)
====
