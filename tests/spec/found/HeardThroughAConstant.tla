---- MODULE HeardThroughAConstant ----
\* L stands for OpL, by the configuration. TLC works OpL's body out each time that somebody asks for L, although OpL has a value of its own. So something is printed at each use, and an argument that has L in it isn't worked out once for the next state, but for each one who asks.
EXTENDS Integers, TLC
CONSTANT L
VARIABLES n, out
OpL == Print("asked", 5)
Twice(p) == p + p + n
Ok(q) == q > 0
Init == n = 0 /\ out = 0
Next == n < 3 /\ n' = n + 1 /\ out' = n
Asked == [][Twice(L + n)' > 0]_n
Spec == Init /\ [][Next]_<<n, out>>
Action == Twice(L)' > 0
====
