---- MODULE WithNextInAnAction ----
\* Directly in an action, a definition of an instance that asks for the next state. What stands in place of its names is a variable, a constant or something made of them.
EXTENDS Integers, TLC
VARIABLES x, y
J == INSTANCE WithNextInAnActionIn WITH k <- 1, v <- x, w <- y
K == INSTANCE WithNextInAnActionIn WITH k <- 2, v <- x, w <- y + 1
P(p) == INSTANCE WithNextInAnActionIn WITH k <- p, v <- x, w <- y
Init == x = 0 /\ y = 5
Next == \/ y' = y + 1 /\ J!Act
        \/ y' = y /\ K!Act
        \/ y' = (y * 2) % 7 /\ P(3)!Act
        \/ x < 4 /\ x' = x + 2 /\ y' = y /\ J!Sum(1) > 0 /\ PrintT(<<"there", J!Sum(x), K!Wide(y), P(2)!Far(x)>>)
====
