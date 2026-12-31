---- MODULE InstanceSeesItsOwna ----
EXTENDS Integers, Sequences
CONSTANT K
VARIABLE v
RECURSIVE Four(_, _, _, _)
Four(a, b, c, d) == IF a > b THEN a ELSE a * K + b * v + c * K + d + K + Four(b + 1, a, d, c)
RECURSIVE Down(_, _, _, _)
Down(a, b, c, d) == IF a = 0 THEN b + c + d + K + v ELSE Down(a - 1, b + K, c + v, d + a * K)
All(x) == LET a == x + 1 b == a + K IN Four(b, a, x, K) + Four(a, b, K, x) + Down(3, a, b, x) + Down(x, b, x, a)
====
