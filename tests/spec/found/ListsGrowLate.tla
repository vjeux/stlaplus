---- MODULE ListsGrowLate ----
\* compiler: -Dstla.compile.after=5 -Dstla.compile.out=64 -Dstla.compile.graph.room=5000
\* Many states with one next state, then some with 20. When their lists become longer, much of the room for the behavior graph is in use already. To see that: -Dstla.compile.out=64 -Dstla.compile.graph.room=5000
EXTENDS Naturals
VARIABLE x
Init == x \in 0..1999
One == x < 2000 /\ (x < 1200 \/ x > 1400) /\ x' = x + 2000
Many == x >= 1200 /\ x <= 1400 /\ \E i \in 1..20 : x' = 2000 + ((x + 97 * i) % 2000)
Stay == x >= 2000 /\ UNCHANGED x
Next == One \/ Many \/ Stay
Spec == Init /\ [][Next]_x /\ WF_x(Next)
Large == <>[](x >= 2000)
Then == (x = 1000) ~> (x = 3000)
====
