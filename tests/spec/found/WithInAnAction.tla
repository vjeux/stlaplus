---- MODULE WithInAnAction ----
\* In an action and in the initial predicate, TLC works out what an instance puts in place of a name again for each use, and in a constraint once. All of them print.
EXTENDS Integers, TLC
VARIABLES x, y
J == INSTANCE WithInAnActionIn WITH k <- Print("k", 1), v <- x, w <- Print(<<"w", x, y>>, y + 1)
P(p) == INSTANCE WithInAnActionIn WITH k <- Print("kp", 2), v <- x, w <- Print(<<"wp", p>>, p)
Init == y = 5 /\ J!First
Next == \/ J!Act /\ y' = y + 1
        \/ P(y)!Act /\ y' = y
Con == J!Con
Can == (ENABLED J!Act) \/ TRUE
====
