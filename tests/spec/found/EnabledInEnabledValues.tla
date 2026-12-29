---- MODULE EnabledInEnabledValues ----
\* The same with one variable, the name of a tuple, a LET and an operator as an argument, with the values in the states. TLC also warns that a variable was changed.
EXTENDS Integers
VARIABLES x, y, n, out
J == INSTANCE EnabledInEnabledInst WITH v <- y, w <- x
Init == x \in {2, 5} /\ y \in {3, 5} /\ n = 0 /\ out = <<>>
Next == n < 60 /\ n' = n + 1 /\ x' = 2 + ((y + 1) % 4) /\ y' = 3 + ((x + y) % 3) /\ out' = <<J!Tuple(n % 6, x), J!One(n % 6, x), J!One(y, 5), J!Named(n % 6, x), J!Named(y, 2), J!Let(n % 6, x), J!Passed(n % 6, x), J!Passed(y, 1), J!Plain(n % 6, x)>>
====
