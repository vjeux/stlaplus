---- MODULE EnabledOfAnArgumentInst ----
EXTENDS Integers, Sequences
CONSTANT k
VARIABLES v, w
S(n) == Len(SelectSeq(<<n, 1, 2>>, LAMBDA x : k = n))
T(n) == S(n)
L(n) == LET z == n + k IN Len(SelectSeq(<<z, 1, 2>>, LAMBDA x : z = x))
F(Op(_), n) == Len(SelectSeq(<<n, 1, 2>>, LAMBDA x : Op(x) /\ x = n))
Other(x) == x # v
G(n) == SelectSeq(<<0, 1, 2>>, LAMBDA x : x = n)
H(a, b, c) == SelectSeq(<<0, 1, 2>>, LAMBDA x : x = a \/ x = b \/ x = c)
Call(n) == ENABLED (v' = v /\ w' = 2 /\ UNCHANGED S(v))
Twice(n) == ENABLED (v' = n /\ w' = 2 /\ UNCHANGED <<w, T(v)>>)
Let(n) == ENABLED (v' = 1 /\ w' = 2 /\ UNCHANGED L(v))
Handed(n) == ENABLED (v' = 1 /\ w' = 2 /\ UNCHANGED F(Other, v))
Primed(n) == ENABLED (v' = 1 /\ w' = 2 /\ G(v)' = G(v))
Kept(n) == ENABLED (v' = 1 /\ w' = 2 /\ \E f \in {[x \in Nat |-> G(v)]} : UNCHANGED f[1])
Row(n) == ENABLED (v' = n /\ w' = v /\ UNCHANGED H(v, w, k))
====
