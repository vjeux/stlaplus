---- MODULE AskedByJavaToo3 ----
\* An operator in Java asks a LAMBDA for its value in another way than TLC does while it makes the initial states or the constants (EvalControl.Clear). So an argument that both ask for can be worked out twice.
EXTENDS Integers, Sequences, TLC
VARIABLES n, out
D(a) == <<SelectSeq(<<1, 2, 3>>, LAMBDA i : i > a), a, SelectSeq(<<3>>, LAMBDA i : i > a)>>
K == D(Print("K", 1))
ASSUME PrintT(D(Print("A", 1)))
Init == n = 0 /\ out = D(Print("I", 1))
Next == n < 2 /\ n' = n + 1 /\ out' = D(Print("N", n))
Inv == D(Print("V", n)) = D(n)
====
