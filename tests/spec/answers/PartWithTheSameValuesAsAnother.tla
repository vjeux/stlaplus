---- MODULE PartWithTheSameValuesAsAnother ----
\* All pages of the list are equal, so all parts of the loop read the same values. What comes out is another set for each part, because the numbers are others.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, s, out
At(q, i) == q[((i - 1) \div 32) + 1][((i - 1) % 32) + 1]
Low(q) == {i \in 1..(32 * Len(q)) : At(q, i) < 3}
Any(q) == \E i \in 1..(32 * Len(q)) : At(q, i) = 7 /\ i > 64
Init == n = 0 /\ s = [p \in 1..5 |-> [k \in 1..32 |-> k % 9]] /\ out = <<>>
Next == n < 8 /\ n' = n + 1 /\ s' = [s EXCEPT ![(n % 3) + 1] = [k \in 1..32 |-> (k + n) % 9]] /\ out' = <<Low(s), Any(s), Any(SubSeq(s, 1, 2))>>
====
