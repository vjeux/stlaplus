---- MODULE AskedByJavaToo4 ----
\* An operator in Java asks a LAMBDA for its value in another way than TLC does while it makes the initial states or the constants (EvalControl.Clear). So an argument that both ask for can be worked out twice.
EXTENDS Integers, Sequences, TLC
VARIABLES n, out
D(a) == LET b == a IN <<b, SelectSeq(<<1, 2>>, LAMBDA i : i > b), a + b>>
K == D(Print("K", 1))
ASSUME PrintT(D(Print("A", 1)))
Init == n = 0 /\ out = D(Print("I", 1))
Next == n < 2 /\ n' = n + 1 /\ out' = D(Print("N", n))
Inv == D(Print("V", n)) = D(n)
====
