---- MODULE EnabledPrimedFilterBad ----
\* compiler: -Dstla.compile.after=3 -Dstla.compile.machine=2
\* Fairness of the whole Next asks for ENABLED <<Next>>_vars. In it, f' is made from what s has got in the line before, through a definition with a filter under a prime. TLC's evaluator has to work the filter out, for the state that ENABLED looks for.
EXTENDS Integers, FiniteSets, TLC
VARIABLES n, s, f
vars == <<n, s, f>>
index(l) == 2 * l.m + (IF l.h THEN 1 ELSE 0)
Open == {7} \cup {index(l) : l \in {x \in s : ~x.h}}
New(l) == TLCEval([m |-> (l.m + n) % 3, h |-> n % 4 = 3])
Step(l) == IF l.h THEN {l} ELSE IF (l.m + n) % 3 = 0 THEN {New(l), TLCEval([m |-> l.m, h |-> TRUE])} ELSE {New(l)}
Init == n = 0 /\ s \in ((SUBSET [m : 0..2, h : {FALSE}]) \ {{}}) /\ f = [u \in Open |-> 0]
Next == /\ n < 12 /\ n' = n + 1
        /\ s' = UNION {Step(l) : l \in s}
        /\ f' = [u \in Open' |-> n % 2]
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Live == <>(n = 12)
Never == <>(n = 13)
====
