---- MODULE WithPassedOn ----
\* What goes to TLC's evaluator from inside of an instance gets a chain which says that v and k are replaced, also if nobody has asked for them yet. In there it comes to definitions of the instance that need them.
EXTENDS Integers, FiniteSets, Sequences, TLC
VARIABLES x, y, out
J == INSTANCE WithPassedOnIn WITH k <- Cardinality({3, 3}), v <- Cardinality({x, y, 9})
K(p) == INSTANCE WithPassedOnIn WITH k <- Cardinality({2, 5}), v <- Cardinality(0..p)
D(a) == <<J!Pair(a), J!Fcns(a), J!Both(a), J!Text(a), J!Two(a)>>
E(a) == <<K(a)!Pair(a), K(a)!Fcns(a), K(a + 1)!Both(a), K(a)!Text(a), K(a)!Two(a)>>
Init == x = 0 /\ y = 2 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (y * 3) % 7 /\ out' = <<D(x), E(x), D(y), E(y)>>
====
