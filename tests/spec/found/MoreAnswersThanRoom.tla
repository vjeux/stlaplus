---- MODULE MoreAnswersThanRoom ----
\* compiler: -Dstla.compile.first=0 -Dstla.compile.answers=1024
\* One state asks more questions than there is room for answers. When the table was full, all answers were forgotten, and the state began again from the start, where the same happened: 129 times, and with another store so many times once more. The result was right, but with 1 GB and a set of 262,144 elements this took a minute, and TLC needs a second.
EXTENDS Integers
VARIABLES n, a
RECURSIVE Sum(_)
Sum(x) == IF x <= 0 THEN 0 ELSE x + Sum(x - 1)
Init == n = 0 /\ a = 0
Next == \/ n < 600 /\ n' = n + 1 /\ a' = 0
        \/ n = 600 /\ n' = 601 /\ a' \in {x \in 0..32767 : Sum(x % 5) >= 0}
====
