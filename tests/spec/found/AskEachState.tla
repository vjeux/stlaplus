---- MODULE AskEachState ----
\* compiler: -Dstla.compile.infer=false
\* A long condition on the first variable keeps many numbers in memory, just where the condition on both of them writes down where it goes on after a question. So that one has to begin at its start for each state. And as long as there is no
\* answer, what the last state has left there is no answer either: here the conditions are true and false in turns.
EXTENDS Integers, FiniteSets
VARIABLES n, v
Deep(k) == LET a == (n + k) % 2 b == (n + 1) % 3 c == (n + 2) % 5 d == (n + 3) % 7 e == (n + 4) % 11 f == (n + 5) % 13 g == (n + 6) % 17 h == (n + 7) % 19 i == (n + 8) % 23 j == (n + 9) % 29 l == (n + 10) % 31 o == (n + 11) % 37
           IN (g + (i * (b + (d * (f + (h * (j + (l * (o + (a * (c + (e * (g + (i * (l + (b * (d + (f * (h + (j * o))))))))))))))))))))
Init == /\ n \in 0..25
        /\ Deep(n) # 5
        /\ v \in {{<<i, j>>, <<j, i>>, <<i, i>>} : i, j \in 0..3}
        /\ (<<n % 4, n % 3>> \in v \/ <<n % 3, n % 2>> \in v)
Next == FALSE /\ UNCHANGED <<n, v>>
====
