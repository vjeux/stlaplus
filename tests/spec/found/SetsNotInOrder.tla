---- MODULE SetsNotInOrder ----
\* x = {} where nobody has sorted x yet: TLC sorts it first, and that fails if its members can't be compared, also if the answer is clear already.
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, out
Many(k) == {k + 3, k, k + 1, IF k = 3 THEN "a" ELSE k + 9}
Asks(s) == IF s = {} THEN 1 ELSE 2
Init == n = 0 /\ out = <<>>
Next == n < 5 /\ n' = n + 1 /\ out' = <<Asks(Many(n)), 1..n = {}, n..1 # {}, (n + 1)..n = {}, 5..5 = {}, Asks(1..n), Asks(n..n), Asks(3..n)>>
====
