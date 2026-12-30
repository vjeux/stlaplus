---- MODULE KnownEmptyInside ----
\* As in KnownEmptyInterval, but the empty set is inside of a record, and of another set, and both are inside of a tuple.
EXTENDS Integers, Sequences, TLC
VARIABLES x, s
Go(z) == x' = z /\ s' = <<[a |-> {}, b |-> 1], {{}, {1}}>>
Init == x = -60 /\ s = <<[a |-> {}, b |-> 1], {{}, {1}}>>
Next ==
  \/ x < 4 /\ Go(x + 1)
  \/ x = 4 /\ Go(99)
  \/ x = 4 /\ x' = 1 /\ s' = <<[b |-> 1, a |-> 1..0], {1..0, {1}}>>
Inv == x # 99
Prop == [](x = 4 => [](x < 3 \/ x > 3))
====
