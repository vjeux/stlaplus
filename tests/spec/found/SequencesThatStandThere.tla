---- MODULE SequencesThatStandThere ----
\* <<>>, <<1, "a">> and <<K, <<2>>>> are one object each for all who ask. Whoever changes one gets a new one, also if somebody looks at the old one afterwards; and each use is one that TLC counts.
EXTENDS Integers, Sequences, TLC
CONSTANTS K, M
VARIABLES n, out
A == <<>>
B(x) == <<1, "a", K, <<M, <<2>>>>, TRUE>>
E(x) == <<>>
Two(x) == <<<<1, 2>>, <<>>, <<K>>>>
Changed(x) == <<[B(x) EXCEPT ![1] = x], B(x), [B(x) EXCEPT ![4][1] = x, ![4][2][1] = @ + x], B(x), Append(B(x), x), B(x), Append(E(x), x), E(x), <<x>> \o B(x), Tail(B(x)), B(x)>>
Same(x) == <<B(x) = B(x + 1), E(x) = A, B(x) # <<x>>, B(x) = <<x, "a", K, <<M, <<2>>>>, TRUE>>, Two(x) = <<<<x, 2>>, <<>>, <<9>>>>, <<>> = Tail(<<x>>), {B(x), B(1), <<>>, A, E(3)}, B(x) \in {<<1>>, B(2)}, Len(B(x)), B(x)[x + 1], DOMAIN B(x)>>
Printed(x) == <<ToString(B(x)), ToString(Two(x)), ToString(E(x))>>
F(x) == [i \in 1..3 |-> <<0, 0>>]
G(x) == LET f == F(x) IN <<[f EXCEPT ![1][2] = x], f, [f EXCEPT ![2] = Append(@, x)], f>>
Init == n = 0 /\ out = <<>>
Next == n < 4 /\ n' = n + 1 /\ out' = <<Changed(n), Same(n), Printed(n), G(n)>>
====
