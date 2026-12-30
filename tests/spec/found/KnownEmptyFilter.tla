---- MODULE KnownEmptyFilter ----
\* As in KnownEmptyInterval, but the last step writes the empty set as a filter. This one was right before, too: TLC lists the filter for the fingerprint, and then it is written like `{}`.
EXTENDS Integers, Sequences, TLC
VARIABLES x, s
Go(z) == x' = z /\ s' = {}
Init == x = -60 /\ s = {}
Next ==
  \/ x < 4 /\ Go(x + 1)
  \/ x = 4 /\ Go(99)
  \/ x = 4 /\ x' = 1 /\ s' = {y \in 1..3 : FALSE}
Inv == x # 99
Prop == [](x = 4 => [](x < 3 \/ x > 3))
====
