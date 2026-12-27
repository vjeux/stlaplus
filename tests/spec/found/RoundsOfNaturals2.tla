---- MODULE RoundsOfNaturals2 ----
EXTENDS Naturals
VARIABLES n, q
Init == n = 0 /\ q = 0
Next == n < 40 /\ n' = n + 1 /\ q' = (0 - 1) + ((0 - (n' % 5)) \div 3)
Inv == n < 5 \/ q # 0 - 1
====
