---- MODULE PagesBesideOthers ----
\* many states
\* tlc: -Dtlc2.tool.queue.DiskStateQueue.BufSize=16
\* compiler: -Dstla.compile.crew=4 -Dstla.compile.crew.while=0 -Dstla.compile.crew.least=2 -Dstla.compile.crew.piece=2 -Dstla.compile.crew.order=true -Dstla.compile.after=5
\* As KeptOnDisk, with several threads that search in the order of one: they may only go on behind the end of a page of TLC's queue when somebody has looked at the next one. The pages have 16 states here, so the ones with p = 2 are on the disk, but for the last eight, and A has a list there.
\* These states only hand it on, and nobody looks at it. The few with p = 3 stand on the last page, which never gets full, so they still have what they got. Only then it shows: the union begins with <<3, 1>> with a list, and else with <<9, 1>>. The pages begin with n = 4, 20, 36, ..., 196.
EXTENDS Integers, TLC
VARIABLES p, n, f, x
A == {3, 4} \X {1}
Init == p = 0 /\ n = 0 /\ f = A /\ x = <<0, 0>>
Next == \/ p = 0 /\ p' = 1 /\ n' \in 0..203 /\ UNCHANGED <<f, x>>
        \/ p = 1 /\ p' = 2 /\ f' = A /\ UNCHANGED <<n, x>>
        \/ p = 2 /\ n \in {3, 4, 5, 36, 100, 163, 164, 203} /\ p' = 3 /\ UNCHANGED <<n, f, x>>
        \/ p = 3 /\ p' = 4 /\ x' \in f \cup {<<9, 1>>} /\ UNCHANGED <<n, f>>
====
