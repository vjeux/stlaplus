---- MODULE ViolatedLongBeforeTheEnd ----
\* Ten million states, and a temporal property that is violated after a few. TLC checks for the first time after three seconds, when it has some hundred thousand states. With several workers the search here had millions by then, and a graph of them
\* that a little memory does not take. Now it looks for a counterexample at two early places, as with one worker (`Live.early`).
\* workers: 4
\* with a store
\* many states
\* long states
EXTENDS Integers
VARIABLES a, b, c, d
vars == <<a, b, c, d>>
Init == a = 0 /\ b = 0 /\ c = 0 /\ d = 0
Next == \/ a < 55 /\ a' = a + 1 /\ UNCHANGED <<b, c, d>>
        \/ b < 55 /\ b' = b + 1 /\ UNCHANGED <<a, c, d>>
        \/ c < 55 /\ c' = c + 1 /\ UNCHANGED <<a, b, d>>
        \/ d < 55 /\ d' = d + 1 /\ UNCHANGED <<a, b, c>>
        \/ a = 0 /\ b = 1 /\ UNCHANGED <<a, c, d>> /\ b' = 0
Spec == Init /\ [][Next]_vars /\ WF_vars(Next)
Moves == <>(a > 2)
Answers == (b # 0 ~> c \in 0..55)
Often == []<>(d >= 0)
Later == [](c # 0 => <>(b \in 0..55 \/ d = 0))
====
