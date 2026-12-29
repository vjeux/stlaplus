---- MODULE FirstStatesFromALongConstant ----
\* It takes long to work out S, and there are few initial states: then nobody does that ahead of time more than once.
EXTENDS Integers
VARIABLES n, p
S == {q \in (1..70) \X (1..70) : q[1] * q[2] = 60 /\ (\A i \in 1..3 : q[(i % 2) + 1] > 0)}
Init == n \in 0..2 /\ p \in {q \in {<<a[2], a[1]>> : a \in S} : q[1] > n + 3}
Next == n < 5 /\ n' = n + 1 /\ p' = <<p[2], p[1]>>
Inv == p[1] * p[2] = 60
====
