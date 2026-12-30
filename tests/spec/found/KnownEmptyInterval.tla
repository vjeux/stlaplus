---- MODULE KnownEmptyInterval ----
\* As in KnownWrittenAnotherWay, but the value is the empty set: `{}` in all states, and `1..0` in the last step. The code has no words at all for the other way of writing, so nobody could look the state up. It counted as a new one, and TLC's second error was missing.
EXTENDS Integers, Sequences, TLC
VARIABLES x, s
Go(z) == x' = z /\ s' = {}
Init == x = -60 /\ s = {}
Next ==
  \/ x < 4 /\ Go(x + 1)
  \/ x = 4 /\ Go(99)
  \/ x = 4 /\ x' = 1 /\ s' = 1..0
Inv == x # 99
Prop == [](x = 4 => [](x < 3 \/ x > 3))
====
