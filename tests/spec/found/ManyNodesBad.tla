---- MODULE ManyNodesBad ----
\* compiler: -Dstla.compile.after=5 -Dstla.compile.nodes=2
\* not through the disk
\* Properties whose nodes need several words if few of them go into one, and thousands of new states in one go of the search: there has to be room for what is said about all of their nodes. To see that: -Dstla.compile.nodes=2
EXTENDS Naturals
VARIABLE x
Init == x = 0
Next == \/ x < 40 /\ \E i \in 1..60 : x' = 60 * x + i
        \/ x >= 40 /\ x' = x
Spec == Init /\ [][Next]_x /\ WF_x(Next)
Later(m, k) == (x % m = k) ~> (x >= 40)
A == Later(7, 1) /\ Later(5, 2) /\ Later(3, 1)
B == Later(11, 3) /\ Later(4, 1) /\ Later(3, 2)
C == Later(3, 0) /\ Later(2, 1) /\ Later(13, 5)
D == Later(6, 3) /\ Later(9, 2) /\ []<>(x >= 40)
E == Later(17, 3) /\ Later(8, 1) /\ ((x % 10 = 7) ~> (x > 2390))
F == Later(19, 4) /\ Later(12, 5) /\ <>[](x >= 40)
====
