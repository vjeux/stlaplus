---- MODULE ConstFirst ----
\* A definition in place of a constant is worked out before all others. What it uses has no value then, and gets one later: whoever asks for it after that must find the value, and not work the definition out again.
EXTENDS Integers, FiniteSets, TLC
CONSTANTS K, L
VARIABLES v, out
Base == Print("base", 3)
Draw == RandomElement(1..1000)
Set == {i \in 0..5 : i > Base}
Helper(a) == IF a > 100 THEN 0 ELSE a + Base
Drawn(a) == IF a > 100 THEN 0 ELSE a + Draw
Sets(a) == IF a > 100 THEN {} ELSE Set \cup {a}
OpK == Helper(1) + Cardinality(Sets(2))
OpL == IF Drawn(1) > 0 THEN 2 ELSE 3
After == Helper(2)
Init == v = 0 /\ out = <<>>
Next == v < 3 /\ v' = v + 1 /\ out' = <<K, L, After, Helper(v), Drawn(v) - Drawn(0), Sets(v)>>
====
