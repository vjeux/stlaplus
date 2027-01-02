---- MODULE MarkOfARecordUnderAPrime ----
EXTENDS Integers, TLC
\* The fields of p stand in TLC's order, so sorting it only sets a mark. But `1 \in DOMAIN p` fails with another text when the mark is there. Under a prime TLC works p out again for each one who asks, so it isn't: a record in order may not stay either (LazyValue.keeps).
VARIABLES n, out
V(k) == [a |-> k, b |-> 1]
F(p) == IF p = V(4) THEN 0 ELSE IF n < 400 THEN 1 ELSE IF 1 \in DOMAIN p THEN 1 ELSE 2
Init == n = 0 /\ out = 0
Next == n < 500 /\ n' = n + 1 /\ out' = (F(V(n % 7)))'
====
