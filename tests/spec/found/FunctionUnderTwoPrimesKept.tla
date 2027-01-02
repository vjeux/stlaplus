---- MODULE FunctionUnderTwoPrimesKept ----
\* The same with a definition that gives a function at its end, and that has an answer from before.
EXTENDS Integers
VARIABLES n, out
RECURSIVE Row(_)
Row(k) == IF k = 0 THEN [y \in 1..2 |-> y] ELSE Row(k - 1)
Now == n
Later == (Row(3))' = <<1, 2>>
Init == n = 0 /\ out = 0
Next == n < 30 /\ Row(3) = <<1, 2>> /\ n' = n + 1 /\ out' = (IF n > 20 THEN Now' ELSE 0)
====
