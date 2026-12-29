---- MODULE PrintsAgainAfterEnabled ----
\* x has its value when D1 is called. Then ENABLED asks for it in the next state, and TLC forgets the value. So y = x + k works x out once more, and prints again.
\* D1 itself asks in one state only, and that is why y was worked out before ENABLED.
EXTENDS Integers, TLC
VARIABLE n
W(k, e) == IF PrintT(k) THEN e ELSE e
D1(y, z) == z /\ y >= 0
D2(x) == x = x /\ (\E k \in {0, 1} : D1(x + k, (ENABLED (n' = n + 1 /\ ((x + k))' = (x + k)))))
D3(y) == D2(W("m3", y))
\* The same with a field, an element, and a name of a LET.
E1(r) == r = r /\ D1(r.a, ENABLED (n' = n + 1 /\ r' = r)) /\ D1(r.b[2], ENABLED (n' = n + 1 /\ r.b' = r.b))
E2(x) == LET y == W("l", x) IN y = y /\ D1(y, ENABLED (n' = n + 1 /\ y' = y)) /\ D1(y % 5, ENABLED (n' = n + 1 /\ y' = y))
Inv == \/ D3(W("u0", 7))
       \/ E1(W("r", [a |-> n, b |-> <<1, n>>]))
       \/ TRUE
Two == E1(W("r", [a |-> n, b |-> <<1, n>>])) \/ E2(W("t", n)) \/ TRUE
Init == n = 0
Next == n < 1 /\ n' = n + 1
====
