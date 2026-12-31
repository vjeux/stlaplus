---- MODULE LevelInAFunctionThatIsKept ----
\* f and the filter are kept as they were written, and have the states of the place where they were made. Each of them asks for the level there, in the state before and in the one after.
EXTENDS Integers, TLC
VARIABLES x, up
F(a) == [i \in Nat |-> i + a + 10 * TLCGet("level")]
S(a) == {t \in SUBSET (1..2) : \A i \in t : i < a + TLCGet("level")}
G(a) == LET b == a + TLCGet("level") IN <<b, F(b)[1], {} \in S(b)>>
Init == x = 0 /\ up = <<>>
Next == \/ x < 4 /\ x' = x + 1 /\ up' = <<G(x), F(x)[2], G(x')>> /\ PrintT(up')
        \/ x = 3 /\ x' = 7 /\ up' = <<F(x')[0]>>
Inv == G(x)[1] >= TLCGet("level") /\ F(0)[0] = 10 * TLCGet("level")
====
