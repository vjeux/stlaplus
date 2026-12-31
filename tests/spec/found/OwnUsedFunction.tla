---- MODULE OwnUsedFunction ----
EXTENDS Integers, OwnUsed
\* java: OwnUsed
\* A function with fewer values than arguments that the user's class has compared itself. TLC fails while it sorts it there, and again when somebody asks for its arguments. Here it counted as sorted after the first time, because its arguments are in order.
VARIABLE n
F == Used(1)
Init == n = 0
Next == n' = (n + 1) % 60
Inv == n < 40 \/ DOMAIN F = {1, 2, 3}
====
