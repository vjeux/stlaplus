(*  Title:      tests/programs.ML

Makes test programs with a generator, keeps those that the original compiles and that end soon, and writes them into one file, with the
answers of the original next to it. This runs in the original Isabelle/ML.
*)

structure Programs =
struct

(* random numbers: the same for the same seed, everywhere *)

val state = Unsynchronized.ref 1;
fun next () = (state := (! state * 1103515245 + 12345) mod 2147483648; ! state div 65536);
fun below n = next () mod n;
fun between a b = a + below (b - a + 1);
fun chance percent = below 100 < percent;
fun pick l = nth l (below (length l));
fun times n f = map f (0 upto n - 1);
fun shuffle [] = []
  | shuffle l = let val i = below (length l) in nth l i :: shuffle (nth_drop i l) end;


(* the original *)

fun compile text = ML_Compiler0.ML ML_Env.context {debug = false, file = "", line = 1, verbose = false} text;

fun compiles text = (compile text; true) handle ERROR _ => false;

val answers: string list Unsynchronized.ref = Unsynchronized.ref [];
fun answer s = Unsynchronized.change answers (cons s);

(*The answers of a program that has been compiled, unless it takes too long.*)
fun run name =
  let
    val _ = answers := [];
    val ok = (Timeout.apply (Time.fromSeconds 20) compile ("val _ = " ^ name ^ ".run ();"); true) handle Timeout.TIMEOUT _ => false;
  in if ok then SOME (rev (! answers)) else NONE end;


(* the file *)

(*help: the name of the file help.ML; make: the text of program number i, which declares a structure "P" ^ i*)
fun write {help, make, number, seed, file} =
  let
    val _ = state := seed * 7919 + 1;
    val help_text = File.read (Path.explode help);
    val _ = compile help_text;
    val _ = compile "val _ = Help.write := Programs.answer;";
    fun program i =
      let
        val text = make i;
        val name = "P" ^ string_of_int i;
      in
        if compiles text then
          (case run name of
            SOME lines => SOME (name, text, lines)
          | NONE => (TextIO.print (name ^ " takes too long\n"); NONE))
        else (TextIO.print (name ^ " is not valid\n"); NONE)
      end;
    val ps = map_filter program (0 upto number - 1);
    val main =
      "\nstructure Main =\nstruct\n\nfun run () =\n (" ^ space_implode ";\n  " (map (fn (name, _, _) => name ^ ".run ()") ps) ^
        ";\n  OS.Process.exit OS.Process.success);\n\nend;\n";
    val _ = File.write (Path.explode file) (help_text ^ "\n" ^ space_implode "\n" (map #2 ps) ^ main);
    val _ = File.write (Path.explode (file ^ ".answers")) (implode (maps #3 ps));
  in TextIO.print (string_of_int (length ps) ^ " programs with " ^ string_of_int (length (maps #3 ps)) ^ " answers\n") end;

end;
