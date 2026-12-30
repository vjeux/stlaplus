---- MODULE KnownEmptyFunction ----
\* As in KnownEmptyInterval, but with a function that has no arguments: the empty sequence in all states, and in the last step a function.
EXTENDS Integers, Sequences, TLC
VARIABLES x, s
Go(z) == x' = z /\ s' = <<>>
Init == x = -60 /\ s = <<>>
Next ==
  \/ x < 4 /\ Go(x + 1)
  \/ x = 4 /\ Go(99)
  \/ x = 4 /\ x' = 1 /\ s' = [y \in {} |-> 1]
Inv == x # 99
Prop == [](x = 4 => [](x < 3 \/ x > 3))
====
