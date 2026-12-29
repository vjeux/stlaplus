---- MODULE WithInAnActionIn ----
EXTENDS Integers, TLC
CONSTANT k
VARIABLES v, w
Long(a) == k + a + (IF a > 1 THEN k ELSE k + 1) + (IF a > 2 THEN k * 2 ELSE k) + (IF a > 3 THEN 1 ELSE 2) + (IF a > 4 THEN 1 ELSE 2) + (IF a > 5 THEN 1 ELSE 2) + k
Wide(a) == w + a + (IF a > 1 THEN w ELSE w + 1) + (IF a > 2 THEN w * 2 ELSE w) + (IF a > 3 THEN 1 ELSE 2) + (IF a > 4 THEN 1 ELSE 2) + (IF a > 5 THEN 1 ELSE 2) + w
Calls(a) == Long(a) + Long(a + 1) + Wide(a) + Wide(a + 1)
Small(a) == k + k + w + w + a
Act == v < 3 /\ v' = v + 1 /\ PrintT(<<"calls", Calls(v)>>) /\ PrintT(<<"small", Small(v)>>)
First == v = 0 /\ PrintT(<<"first", Calls(1), Small(1)>>)
Con == PrintT(<<"con", Calls(2)>>)
====
