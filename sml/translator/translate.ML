(*  Title:      translate.ML

The whole translation. The files are loaded in this order: dump, core, elab, ledger, types, simp, lift, dead, direct, unused, program,
blood, static, prim, analysis, waits, special, usual, gen, whole, files, tables, translate; often.txt and usual.txt have to be in the
current directory. The environment says where things are:

  SML_DUMPS   files with typed trees, in the order in which their programs are loaded
  SML_ROOTS   for the names of files in them: prefix=directory of the result=directory of the source, separated by ;
  SML_BOOT    the number of the first program that is not loaded at the start but when a theory asks for it
  SML_RUNTIME the directory of the runtime, whose names are taken
  SML_OUT     the directory for the result
  SML_CLOSURES  if it is there: a file for the names of the functions in the tables of tables/calls.blood
  SML_USUAL     if it is there: another file for usual.txt
*)

structure Translate =
struct

open Core Program Files;

fun env name = (case OS.Process.getEnv name of SOME s => s | NONE => raise Fail ("environment variable " ^ name));

fun message s = TextIO.print (s ^ "\n");

(*Files that only load others.*)
val loaders = ["ROOT0.ML", "ROOT.ML", "./basis/build.sml", "./bootstrap/Stage7.sml"];
val main_file = "main.ML";
fun is_loader (p: program) = member (op =) loaders (#file p);

(*Parts of the basis library that are only there for calls of C functions, signals and the network. Their values stay
  empty, and a use of one of them is a trap.*)
val unused = map (fn n => "./basis/" ^ n)
 ["ForeignConstants.sml", "ForeignMemory.sml", "Foreign.sml", "Signal.sml", "Socket.sml", "NetProtDB.sml", "NetServDB.sml", "GenericSock.sml",
  "INetSock.sml", "INet6Sock.sml", "UnixSock.sml", "Real32.sml", "PackReal32Boxed.sml"];

fun skip_evals (p: program) : program =
  if is_loader p orelse member (op =) unused (#file p) orelse #file p = "" andalso #l1 (#loc p) = 0 then
    {file = #file p, loc = #loc p, items = map (fn Eval (e, _, _) => Skip e | it => it) (#items p), text = #text p, number = #number p}
  else p;

(*Names that the runtime declares. Those of its system calls tell which ones there are.*)
fun read_runtime dir =
  let
    val names = ["value", "heap", "gc", "numbers", "sys", "errors", "rts", "thread", "statistics", "pretty", "compiler", "image", "start"];
    (*functions for each number of values that it uses*)
    fun numbers s = map_filter Int.fromString (String.fields (fn c => c = #"_") s);
    fun note w =
      (case try (unprefix "ap_") w of
        SOME s => if forall_string (fn c => c = "_" orelse Symbol.is_ascii_digit c) s then Gen.note_ap (numbers s) else ()
      | NONE => ["tup", "con", "closure", "poll", "enter", "enter_quiet"] |> List.app (fn p =>
          (case try (unprefix p) w of
            SOME s =>
              if s <> "" andalso forall_string Symbol.is_ascii_digit s
              then ignore (if String.isPrefix "enter" p then Gen.frame p (hd (numbers s)) 0 else Gen.arity p (hd (numbers s))) else ()
          | NONE => ())));
    fun note_words l = List.app note (String.tokens (fn c => not (Char.isAlphaNum c orelse c = #"_" orelse c = #".")) l);
    fun word s = Substring.string (Substring.takel (fn c => Char.isAlphaNum c orelse c = #"_" orelse c = #".") (Substring.full s));
    fun declared line =
      get_first (fn p => Option.map word (try (unprefix p) line)) ["fn ", "const ", "struct "];
    fun line l =
      let
        val _ = note_words l;
        val l = perhaps (try (unprefix "@cold ")) l |> perhaps (try (unprefix "@inline(always) ")) |> perhaps (try (unprefix "@cold "))
          |> perhaps (try (unprefix "@overflow(wrap) ")) |> perhaps (try (unprefix "@derive(Copy) ")) |> perhaps (try (unprefix "@derive(Copy, Eq) "))
          |> perhaps (try (unprefix "@repr(C) ")) |> perhaps (try (unprefix "@derive(Copy) ")) |> perhaps (try (unprefix "pub "));
      in
        (case declared l of
          SOME n =>
            (Unsynchronized.change Elab.used_names (Symtab.update (n, 1));
              if exists_string (fn c => c = ".") n then () else Unsynchronized.change Elab.keywords (Symtab.update (n, ()));
              (case try (unprefix "Rts.") n of SOME r =>
                Unsynchronized.change Prim.rts (Symtab.update (r, (String.isSubstring " fails {" l, String.isSubstring " needs {" l))) | NONE => ()))
        | NONE => ())
      end;
  in
    names |> List.app (fn n => String.fields (fn c => c = #"\n") (read_source (dir ^ "/" ^ n ^ ".blood") handle IO.Io _ => "") |> List.app line)
  end;

val main_files = Unsynchronized.ref (Symtab.empty: string list Symtab.table);   (*lines, the last ones first*)
val pending = Unsynchronized.ref (Symtab.empty: ((int * string list) list * string list) Symtab.table);

fun add_lines path ls = Unsynchronized.change main_files (Symtab.map_default (path, []) (fn old => rev ls @ old));

val namespace = "isabelle";

(*The start of a file: its first comment, then the namespace.*)
fun open_file ({path, source}: target) =
  if Symtab.defined (! pending) path then ()
  else
    let
      val text = (case source of SOME s => (read_source s handle IO.Io _ => "") | NONE => "");
      val comments = source_comments text |> map (apsnd comment_text);
      val lines = String.fields (fn c => c = #"\n") text;
      val (head, rest) = (case comments of (l, c) :: cs => if l <= 3 then (c, cs) else ([], comments) | [] => ([], []));
      val _ = Unsynchronized.change pending (Symtab.update (path, (rest, lines)));
    in add_lines path (map ascii head @ ["namespace " ^ namespace, ""]) end;

fun program_lines target (p: program) init =
  let
    val _ = open_file target;
    val (comments, source) = the (Symtab.lookup (! pending) (#path target));
    val _ = Blood.comments := map (apsnd (map ascii)) comments;
    val ls = maps (item_lines source) (#items p) @ (case code_body init of XUnit => [] | _ => maps function_lines (Whole.parts_of init) @ function_lines init);
    val _ = Unsynchronized.change pending (Symtab.update (#path target, (! Blood.comments, source)));
  in add_lines (#path target) ls end;

fun main () =
  let
    val _ = roots := map (fn s => case space_explode "=" s of [a, b, c] => (a, b, c) | _ => raise Fail "SML_ROOTS") (space_explode ";" (env "SML_ROOTS"));
    val out = env "SML_OUT";
    val _ = read_runtime (env "SML_RUNTIME");
    val _ = List.app (fn n => Unsynchronized.change Elab.used_names (Symtab.update (n, 1))) ["apply", "load", "run_program", "main", "Pretty.argument"];
    (*names that sml/runtime uses*)
    val _ = List.app (ignore o Static.string) ["Interrupt", "Fail", "Thread", "Conversion", "Div", "Overflow", "Size", "Subscript", "SysErr", "Match", "Bind"];
    (*the last file was written by a process that started from the state after those of the one before it*)
    val dumps = space_explode ";" (env "SML_DUMPS");
    val _ = fold (fn (i, name) => fn tables =>
      let val tables = if i > 0 andalso i = length dumps - 1 then tables else Dump.new_tables ()
      in read tables name; tables end) (map_index I dumps) (Dump.new_tables ());
    val _ = List.app (fn s => message ("not translated: " ^ s)) (rev (! errors));
    (*what has no file is the command line of the process that wrote the trees*)
    val _ =
      (case filter_out (String.isPrefix ":0:") (! errors) of
        [] => ()
      | es => raise Fail (string_of_int (length es) ^ " programs are not translated"));
    val ps = map skip_evals (rev (! programs));
    val boot = the (Int.fromString (env "SML_BOOT"));
    val _ = note_fctors ps;
    val ms = Whole.all_markers ps;
    val _ = ms |> List.app (fn m => List.app (fn p => if Whole.is_fun_param p then Whole.make_impl m p else ()) (fctor_params (marker_fctor m)));
    val _ = List.app (fn p: program => List.app Whole.functor_init (#items p)) ps;
    val inits = ps |> map (fn p: program =>
      Whole.init_code NONE ("Init." ^ String.translate (fn c => if Char.isAlphaNum c then String.str c else "_") (base_name (#file p)) ^ "_" ^ string_of_int (#number p)) (#items p));
    (*the runtime passes this function to printers*)
    val argument =
      let val k = new_var "k" RV true; val x = new_var "x" RV false; val d = new_var "depth" RV true in
        Code {id = new_id (), name = "Pretty.argument", owner = NONE, env = [k], pars = [PN [x, d]], ret = RV,
          body = Unsynchronized.ref (XPrim ("PrettyAt", Dump.TBad, [XVar k, XVar x, XVar d])), ty = Dump.TBad, loc = no_loc}
      end;
    val codes = argument ::
      maps (fn p: program => maps Whole.item_codes (#items p)) ps @ map #2 (Symtab.dest (! Lift.shared)) @
      maps (fn (_, (c, cs)) => c :: cs) (Symtab.dest (! Whole.impl_codes)) @ map #2 (Inttab.dest (! Whole.fctor_inits)) @ inits @ maps #2 (Inttab.dest (! Whole.init_parts));
    val _ = Lift.short_cuts codes;
    val _ = Dead.run codes;
    val _ = Direct.read_usual (the_default "usual.txt" (OS.Process.getEnv "SML_USUAL"));
    val fixed = Inttab.make_set (map (code_id o #1 o #2) (Symtab.dest (! Whole.impl_codes)));
    val codes = codes @ Direct.run fixed codes;
    val codes = codes @ Waits.run codes;
    (*each of these two can make work for the other one*)
    fun again codes =
      let
        val new = Special.run fixed codes;
        val codes = codes @ new;
        val new' = Direct.run fixed codes;
      in if null new andalso null new' then codes else again (codes @ new') end;
    val codes = again codes;
    val _ = Usual.run fixed codes;
    val _ = Unused.run codes;
    val main_code = (case find_first (fn c => code_name c = "Main.run") codes of SOME c => c | NONE => raise Fail "no function Main.run");
    val _ = by_id := Inttab.build (fold (fn c => Inttab.update (code_id c, c)) codes);
    val _ = message (string_of_int (length ps) ^ " programs, " ^ string_of_int (length codes) ^ " functions");
    fun fixed e =
      (case e of
        XSet (t, _, XExnId _) => if is_none (top_owner t) then Unsynchronized.change Gen.fixed_exns (Inttab.update (top_id t, ())) else ()
      | _ => fold_cx (fn e => fn () => fixed e) e ());
    val _ = List.app (fixed o code_body) codes;
    val _ = Analysis.analyze codes;
    (*what can be reached*)
    val _ = Unsynchronized.change Lift.shared (Symtab.update ("pretty argument", argument));
    val _ = reach ((XCall (main_code, NONE, [XUnit]), NONE) :: (XFun (argument, NONE, 0, [XInt 0]), NONE) :: map (fn c => (code_body c, NONE)) inits);
    val _ = is_reached := Inttab.build (Symtab.fold (fn (_, (c, _)) => Inttab.update (code_id c, ())) (! reached) #> fold (fn c => Inttab.update (code_id c, ())) inits);
    val live = filter reached_code codes;
    val _ = message (string_of_int (length live) ^ " of them are used, in " ^ string_of_int (Symtab.size (! reached)) ^ " instances");
    val impls = maps (fn (_, (c, cs)) => c :: cs) (Symtab.dest (! Whole.impl_codes)) |> filter_out reached_code;
    val _ = note_closures (live @ impls);
    val _ = find_uses ms (live @ impls);
    val _ = find_uses ms (live @ impls);
    val _ = find_uses ms (live @ impls);
    val _ = note_params ();
    val _ = note_markers ms;
    val _ = place_instances ms;
    val _ = read_often "often.txt";
    val _ = number_closures ();
    val _ = message (string_of_int (Symtab.size (! words)) ^ " closures of " ^ string_of_int (Symtab.size (! Gen.shapes)) ^ " shapes");
    (*programs without a file belong to the next one that has one*)
    fun targets [] = []
      | targets ((p: program, i) :: rest) =
          let
            val t =
              if #file p <> "" then target_of (#file p)
              else get_first (fn (q: program, _) => if #file q <> "" andalso not (is_loader q) then target_of (#file q) else NONE) rest;
          in (p, i, the_default {path = "pure/toplevel.blood", source = NONE} t) :: targets rest end;
    val failed = Unsynchronized.ref 0;
    val _ = targets (ps ~~ inits) |> List.app (fn (p, i, t) =>
      program_lines t p i
        handle Error (msg, l) =>
          (failed := ! failed + 1; message ("ERROR " ^ #file p ^ " " ^ file_name (#file l) ^ ":" ^ string_of_int (#l1 l) ^ ": " ^ msg))
        | exn => (message ("FAILED at " ^ #file p ^ ":" ^ string_of_int (#l1 (#loc p))); raise exn));
    (*functions that belong to no file*)
    val _ = add_lines "basis/primitives.blood" (["// Primitives and constructors that are used as values.", "namespace " ^ namespace, ""] @
      map (con_line o #2) (Symtab.dest (! Elab.compiler_cons)) @ [""] @ maps (function_lines o #2) (Symtab.dest (! Lift.shared)));
    val _ = if ! failed = 0 then () else raise Fail (string_of_int (! failed) ^ " files are not complete");
    val _ = message "names, arguments of calls, exceptions, handlers, loops and settings that a step had to keep:";
    val _ = Symtab.dest (! steps) |> List.app (fn (step, (i, k)) => message ("  " ^ step ^ ": " ^ string_of_int k ^ " in " ^ string_of_int i ^ " functions and values"));
    val _ = List.app (fn s => message ("LOST: " ^ s)) (rev (! losses));
    val _ = if null (! losses) then () else raise Fail (string_of_int (length (! losses)) ^ " names are lost");
    val _ = List.app message (Gen.report ());
    val written = Inttab.make (map (fn c => (code_id c, ())) (live @ impls));
    val lost =
      Ledger.report message (map code_body (live @ impls)) (map code_body (filter_out (Inttab.defined written o code_id) codes))
        (maps (fn p: program => map_filter (fn Skip e => SOME e | _ => NONE) (#items p)) ps);
    val _ = if lost = 0 then () else raise Fail (string_of_int lost ^ " parts of the source are missing without a reason");
    val (main_program, others) = List.partition (fn (p: program, _) => #file p = main_file) (ps ~~ inits);
    val (first, later) = List.partition (fn (p: program, _) => #number p < boot) others;
    fun calls l = l |> map_filter (fn (p: program, c) =>
      (case code_body c of
        XUnit => NONE
      | _ => SOME ("    vm.program = " ^ string_of_int (#number p) ^ "; " ^ code_name c ^ "(mut vm)" ^ (if #fails (Analysis.code_props c) then "?" else ""))));
    val _ = add_lines "tables/load.blood"
      (["namespace " ^ namespace, "", "// The programs in the order in which they are loaded.", "",
        "pub fn load(mut vm: VM) needs { Os } fails { Ex } {"] @ calls first @ ["}", "",
        "/// The programs of theories, which run when a theory asks for them. Those before the first one of them follow in `load`.",
        "pub const FIRST_LATER: u32 = " ^ string_of_int boot,
        "pub fn run_program(n: u32, mut vm: VM) needs { Os } fails { Ex } {", "    match n {"] @
        map (fn (p: program, c) => "        " ^ string_of_int (#number p) ^ " => { " ^
          (case code_body c of XUnit => "()" | _ => code_name c ^ "(mut vm)" ^ (if #fails (Analysis.code_props c) then "?" else "")) ^ " }") later @
        ["        _ => fail no_program(n, mut vm)", "    }", "}", "",
          "/// What the command line asks for.",
          "pub fn run_main(mut vm: VM) needs { Os } fails { Ex } {"] @ calls main_program @
        ["    " ^ (case code_ret main_code of RU => "" | _ => "let _ = ") ^ "Main.run(mut vm)" ^ (if #fails (Analysis.code_props main_code) then "?" else ""), "}"]);
    val _ = add_lines "tables/programs.blood" (Tables.programs_file namespace (filter (fn p => #number p >= 498 andalso not (#number p >= boot andalso Inttab.defined (! catch_all) (#number p))) ps));
    val _ = add_lines "tables/types.blood" (Tables.types_file namespace);
    val _ = add_lines "tables/calls.blood" (Tables.calls_file namespace);
    val _ = add_lines "tables/objects.blood" (Tables.objects_file namespace);
    val _ = add_lines "tables/constants.blood" (Tables.constants_file namespace);
    (*saved states are only good for the same program*)
    val digest = SHA1.rep (SHA1.digest (space_implode "\n" (maps #2 (Symtab.dest (! main_files)))));
    val _ = add_lines "tables/programs.blood" ["", "/// SHA-1 of all generated files.", "pub const PROGRAM: str = \"" ^ digest ^ "\""];
    val _ = Symtab.dest (! main_files) |> List.app (fn (path, ls) => write_file (out ^ "/" ^ path) (squeeze (rev ls)));
  in message (string_of_int (Symtab.size (! main_files)) ^ " files") end;

end;
