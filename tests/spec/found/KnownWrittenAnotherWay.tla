---- MODULE KnownWrittenAnotherWay ----
\* TLC prints two errors here: the invariant, and then the temporal property, because one of the next states behind the first error is a state that it knows, and from there it goes on to `x = 2`. That state has the value {1, 2} where all others have 1..2. The code had never met this way of writing before, so there was no place for it in the rows, the state counted as a new one, and nothing came behind it: the second error was missing.
EXTENDS Integers
VARIABLES x, s
Go(y) == x' = y /\ s' = 1..2
Init == x = -60 /\ s = 1..2
Next ==
  \/ x < 0 /\ Go(x + 1)
  \/ x = 0 /\ (Go(1) \/ Go(10))
  \/ x = 1 /\ Go(2)
  \/ x = 2 /\ Go(3)
  \/ x \in 10..12 /\ Go(x + 1)
  \/ x = 13 /\ Go(10)
  \/ x = 13 /\ Go(14)
  \/ x = 13 /\ x' = 1 /\ s' = {n \in 0..3 : n \in {1, 2}}
Inv == x # 14
Prop == [](x = 13 => [](x = 10 => [](x = 13 => [](x # 2))))
====
