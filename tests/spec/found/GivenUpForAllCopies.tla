---- MODULE GivenUpForAllCopies ----
\* The quantifier inside has copies that get too long, and it stands in a copy for each member of the sets around it. Each of them wrote its copies again and gave them up again. After two of them there is a loop at once: the one behind that has to stop at the same member, and fail at the same one.
\* compiler: -Dstla.compile.first=0 -Dstla.compile.spread=400
EXTENDS Integers, FiniteSets, Sequences
VARIABLES v, s, f
Init == v = 0 /\ s = {1, 3} /\ f = <<2, 0, 1>>
Next == v < 9 /\ v' = v + 1 /\ s' = s \cup {v % 7} /\ f' = [f EXCEPT ![1 + (v % 3)] = (@ + v) % 5]
Inv == (\A a \in 1..6, b \in s, c \in s \cup {1} : (~((b % 3) + f[1 + (c % 3)] + f[1 + (a % 3)] < 34)) \/ (\A d \in s, g, h \in (1..3) \X (0..2) : (f[1 + (c % 3)] + (a % 3) + d + (h[1] + h[2]) + g[1] + (b % 3) > 5 \/ 12 \div (v - 7) # 99))) \/ v < 4
====
