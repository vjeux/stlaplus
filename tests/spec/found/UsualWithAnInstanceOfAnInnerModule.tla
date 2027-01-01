---- MODULE UsualWithAnInstanceOfAnInnerModule ----
\* The module that an instance takes stands inside of this one. Its own definitions have marks, too, and not only the copies that the instance makes.
EXTENDS Integers, Sequences, FiniteSets
VARIABLES n, out
---- MODULE Within ----
EXTENDS Integers
CONSTANT K
Once(k) == LET q == k + K IN q * q
Reads(k) == IF k > 0 /\ k < 9 THEN Once(k) + Once(k) + 0 * k ELSE 0
====
I == INSTANCE Within WITH K <- 2
Init == n = 0 /\ out = <<>>
Next == n < 5 /\ n' = n + 1 /\ out' = <<I!Reads(1), I!Reads(1), I!Reads(n)>>
====
