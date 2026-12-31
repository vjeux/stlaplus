---- MODULE PagesBesideOthersLater ----
\* many states
\* tlc: -Dtlc2.tool.queue.DiskStateQueue.BufSize=16
\* compiler: -Dstla.compile.crew=4 -Dstla.compile.crew.while=0 -Dstla.compile.crew.least=2 -Dstla.compile.crew.piece=2 -Dstla.compile.crew.order=true -Dstla.compile.after=5
\* As PagesBesideOthers, but the first set that TLC keeps as it was written comes up when the threads are in the middle of their search: only states with n > 1200 make one. That search has to end there, or it goes far behind the end of the page. The states before have 1..2 and {1, 2}, so there is a
\* place for how a value is written already, and no state has to go to TLC. The seven states with p = 3 stand on the last page, which never gets full.
EXTENDS Integers, TLC
VARIABLES p, n, f, x
Init == p = 0 /\ n = 0 /\ f = {} /\ x = <<0, 0>>
Next == \/ p = 0 /\ p' = 1 /\ n' \in 0..1403 /\ UNCHANGED <<f, x>>
        \/ p = 1 /\ p' = 2 /\ f' = (IF n > 1200 THEN {3, 4 + (n % 9)} \X {1} ELSE IF n % 2 = 0 THEN 1..2 ELSE {1, 2}) /\ UNCHANGED <<n, x>>
        \/ p = 2 /\ n > 1200 /\ n % 32 = 19 /\ p' = 3 /\ UNCHANGED <<n, f, x>>
        \/ p = 3 /\ p' = 4 /\ x' \in f \cup {<<999, 1>>} /\ UNCHANGED <<n, f>>
====
