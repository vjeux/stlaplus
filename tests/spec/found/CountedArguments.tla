---- MODULE CountedArguments ----
\* Calls with one, two and three arguments, of which some are never asked for, and one that comes into a context only later: `LET K2 == ... IN` has a name that was a constant's value in f[K2] before.
EXTENDS Integers, Sequences, TLC
CONSTANT K
VARIABLES n, out
One(x) == 5
Two(x, y) == IF x > 1 THEN y ELSE x
Three(x, y, z) == IF x = 0 THEN y ELSE IF x = 1 THEN z ELSE x + y
F(q, i) == q[K] + q[i]
G(q) == <<q[K], q[2]>>
W == INSTANCE CountedArgumentsa WITH K <- n + 1
Init == n = 0 /\ out = <<>>
Next == n < 3 /\ n' = n + 1 /\ out' = <<One(n), Two(n, n + 5), Two(n + 1, n), Three(n, 7, n + 9), Three(2, n, 1), F(<<n, 8, 9>>, n + 1), G(<<n, 2, 3>>), W!H(<<4, 5, 6, 7>>), G(<<3, 2, n>>), W!H(<<n, n + 1, n + 2, 0>>)>>
====
