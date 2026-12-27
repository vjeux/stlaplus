---- MODULE PrintAsMade ----
\* A property prints the state that an action has just made, and TLC writes `{0}` there where the store has the equal `0..0`.
EXTENDS Integers, Sequences, FiniteSets, TLC
VARIABLES n, a, s, q
R0[p0 \in 0..4] == IF p0 = 0 THEN (IF q = <<>> THEN 0 ELSE 1) ELSE IF n = 2 THEN R0[p0 \div 2] ELSE a
RECURSIVE R1(_)
R1(p0) == IF p0 <= 0 THEN q ELSE LET z6 == R1(p0 - 1) IN IF Len(z6) > 4 THEN <<0>> ELSE z6 \o z6
RECURSIVE R2(_, _)
R2(p0, p1) == IF p0 <= 0 THEN R0[3] ELSE p0 + R2(p0 - 1, p1 \ {p0})
RECURSIVE R3(_, _)
R3(p0, p1) == IF p0 <= 0 THEN a ELSE IF TRUE THEN R3(p0 - 1, p1 \cup {p0}) ELSE (IF a \in p1 THEN n ELSE n)
A0 == /\ n < 45
      /\ n' = n + 1
      /\ (n > 1 \/ TRUE)
      /\ a' = ((LET z25 == a IN (LET z29 == n IN n))) % 6
      /\ s' = s
      /\ q' = <<n % 2, a>>
A1 == /\ n < 45
      /\ n' = n + 1
      /\ a' \in 0..3
      /\ s' = {z30 \in (IF (\A z32 \in {} : (z32 < z32)) THEN {(IF n = a THEN a ELSE z35) : z35 \in (IF TRUE THEN {3, 1} ELSE {3, 1})} ELSE s) : z30 < 5}
      /\ q' = <<n % 2, a>>
A2 == /\ n < 45
      /\ n' = n + 1
      /\ (s \subseteq s)
      /\ a' = (R0[3]) % 6
      /\ s' = 0..a
      /\ q' = SubSeq(R1(4) \o <<1, 0, 2>>, 1, 3)
Init == n = 0 /\ a \in 0..3 /\ s \in {{}, {1, 2}, 0..2} /\ q \in {<<>>, <<1, 0>>}
Next == A0 \/ A1 \/ A2
Inv0 == n % 3 # 1 \/ PrintT(<<n, a, s, q>>)
MvX == (n = n) ~> (Inv0 \/ TRUE)
====
