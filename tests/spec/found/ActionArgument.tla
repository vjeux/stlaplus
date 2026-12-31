---- MODULE ActionArgument ----
\* TLC works out the argument of an action again for each one who asks for it, but the argument of a definition in it only once for each call: Both(p) prints once, and p + p twice.
EXTENDS Integers, TLC
VARIABLES n, out
Both(m) == m + m * 10 + m * 100
Twice(m) == Both(m) + Both(m)
Pos(m) == m > 0 /\ m < 100
Step(p) == n < 3 /\ n' = n + 1 /\ out' = <<Both(p), Twice(p), p + p>>
Guard(p) == Pos(p) /\ n < 3 /\ n' = n + 1 /\ out' = <<Twice(p)>>
Start(p) == Pos(p) /\ n = 0 /\ out = <<Both(p)>>
Init == Start(Print("init", 1))
Next == Step(Print("step", n + 1)) \/ Guard(Print("guard", n + 1)) \/ LET q == Print("let", n) IN n < 3 /\ n' = n + 1 /\ out' = <<Both(q), Twice(q)>>
Inv == LET q == Print("inv", n) IN Both(q) + Twice(q) >= 0
====
