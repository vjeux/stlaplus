---- MODULE KeptChangedIn ----
EXTENDS Integers
VARIABLES n, low
Move(i) == low' = [low EXCEPT ![i] = (@ + i) % 50]
Third == low' = [low EXCEPT ![3] = 60 \div (40 - n)]
Second == [low EXCEPT ![2] = low'[2]] = low'
Next == IF low'[3] # low[3] THEN Third ELSE IF low'[1] # low[1] THEN Move(1) ELSE Second
Spec == [][Next]_<<n, low>>
====
