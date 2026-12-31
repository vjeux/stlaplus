---- MODULE AppliedWithARawList ----
\* A list that nobody has sorted yet: what :> and @@ make.
EXTENDS Integers, TLC
VARIABLE n
F(a, b) == (a :> 1) @@ (b :> 2) @@ (a :> 3)
Init == n = 0
Next == n < 3 /\ n' = F(n + 1, n)[n + 1] + n
====
