---- MODULE StateOfAnotherModule3 ----
\* A property of another module: what stands in place of its variable is worked out for the next state, too. TLC keeps no argument there, so each one who asks for it works it out again, and that doubles with each call. The values are the same, and if something prints or fails, that has to be as often as in TLC, and the same text.
EXTENDS Integers, Sequences
VARIABLES x
---- MODULE Counter ----
EXTENDS Integers
VARIABLE v
Up(a) == a + 0
Start == v = v
Step == Up(v)' >= Up(v) \/ v' = v
Spec == Start /\ [][Step]_v
====
F(a) == LET b == a + 1 IN IF b > 100 THEN 0 ELSE b + a - a
G(a, b) == LET s == <<a, b, a>> IN Len(SelectSeq(s, LAMBDA i : i > a)) + s[1]
H(Op(_), a) == Op(a) + Op(a + 1)
L(a) == LET r == [p |-> a, q |-> <<a, a>>] IN r.p + r.q[2]
C == INSTANCE Counter WITH v <- IF x > 1 THEN F(x) ELSE 1 \div (x - 1)
Init == x = 0
Next == x < 3 /\ x' = x + 1
Spec == Init /\ [][Next]_x
Property == C!Spec
Seen == [][(F(x)' > F(x)) \/ (x' = x)]_x
====
