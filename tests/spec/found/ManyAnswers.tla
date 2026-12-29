---- MODULE ManyAnswers ----
\* Each question is asked twice, so it pays off to keep the answers, and then never again. All of them together are larger than the heap.
EXTENDS Integers
VARIABLES x, ok
F(n) == [i \in 0..199 |-> <<n, i, \A k \in 1..1 : k + i > 0>>]
Same(n) == n >= 0 /\ F(n) = F(n)
All(k) == \A i \in 0..1499 : Same(i + k * 1500)
Init == x = 0 /\ ok = TRUE
Next == x < 24 /\ x' = x + 1 /\ ok' = All(x)
====
