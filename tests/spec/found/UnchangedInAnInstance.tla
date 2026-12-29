---- MODULE UnchangedInAnInstance ----
\* UNCHANGED for the variables of an instance, one by one and through a definition.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES x, y, out
P(n, e) == Print(<<n, e>>, e)
vars == <<x, y>>
J == INSTANCE UnchangedInAnInstanceIn WITH u <- y, w <- x + y
A(k) == J!Same(k)
B(k) == J!Both(k)
C(k) == J!Fst(k)
Init == x = 0 /\ y = 5 /\ out = <<>>
Next == x < 4 /\ x' = x + 1 /\ y' = (IF x = 2 THEN y + 1 ELSE y) /\ out' = <<A(x), B(x), C(x), (J!Low(x))'>>
====
