(* The files that tlapm keeps in its cache: the fingerprints and the last ten versions of them, each with the modules of that run.
   Two programs do the same runs, one after the other, in directories of their own. After each run these have to be the same: what
   they print, how they end, and in the cache names, kinds, modes, owners, access lists, sizes, and content without its dates.
   Times count, to the nanosecond, for what is older than an hour, such as copies of old modules: the others are from these runs.
   Of a saved module (`.xtla`) only the size counts, because it has the checksum of the program in it, and of a file that nobody
   may read as well. After two runs at the same time it only counts that there is one file of fingerprints, that there are not
   more than ten versions, and that nothing unfinished is left.

   history [-w DIR] [-k] [-v] REFERENCE PORT [NAME...]

   A run takes a second at least, because the names of the versions are times. *)

let dir = ref "history.out" and keep = ref false and verbose = ref false
let sh = Printf.sprintf
let read f = try In_channel.with_open_bin f In_channel.input_all with Sys_error e -> e
let write f s = Out_channel.with_open_bin f (fun oc -> output_string oc s)
let run c = let i = Unix.open_process_in c in let t = In_channel.input_all i in ignore (Unix.close_process_in i); t
let replace p by s = Str.global_replace (Str.regexp p) by s

let find_text t s = match Str.search_forward (Str.regexp_string t) s 0 with _ -> true | exception Not_found -> false

let easy = "---- MODULE Easy ----\nTHEOREM TRUE OBVIOUS\n====\n"
let two = "---- MODULE Two ----\nEXTENDS Easy, Naturals\nTHEOREM 1 + 1 = 2 OBVIOUS\nTHEOREM \\A x \\in Nat : x >= 0 BY SMT\n====\n"

type step =
  | Do of string  (** a line for the shell *)
  | T of string list  (** tlapm with these options *)
  | Env of string * string list  (** the same with a line for the shell in front: variables, limits *)
  | Both of string list  (** two at the same time *)

let many n l = List.concat (List.init n (fun _ -> l))
let history = ".tlacache/Easy.tlaps/fingerprints.history"
let cases =
  [ "twelve times", many 12 [ T [ "Easy.tla" ] ];
    "two modules", many 3 [ T [ "Two.tla" ] ] @ [ Do "touch -d '2001-02-03 04:05:06.123456789' Easy.tla; chmod 600 Two.tla"; T [ "Two.tla" ]; T [ "Two.tla"; "Easy.tla" ]; T [ "Easy.tla"; "Two.tla" ] ];
    "clean", [ T [ "Two.tla" ]; T [ "--cleanfp"; "Two.tla" ]; T [ "--cleanfp"; "Two.tla" ]; T [ "Two.tla" ] ];
    "not used", [ T [ "Two.tla" ]; T [ "--nofp"; "Two.tla" ]; T [ "--safefp"; "Two.tla" ]; T [ "--nofpl"; "3"; "3"; "Two.tla" ]; T [ "--noproving"; "Two.tla" ] ];
    "erased", [ T [ "Two.tla" ]; T [ "--erasefp"; ".tlacache/Two.tlaps/fingerprints"; "zenon" ]; T [ "--erasefp"; ".tlacache/Two.tlaps/fingerprints"; "isabelle" ]; T [ "Two.tla" ] ];
    "from another file", [ T [ "Two.tla" ]; Do "cp -p .tlacache/Two.tlaps/fingerprints mine"; T [ "--usefp"; "mine"; "Two.tla" ]; Do "cd .tlacache/Two.tlaps; cp -p ../../mine 'a file'"; T [ "--usefp"; ".tlacache/Two.tlaps/a file"; "Two.tla" ] ];
    "damaged", [ T [ "Easy.tla" ]; T [ "Easy.tla" ]; Do "echo nothing > .tlacache/Easy.tlaps/fingerprints"; T [ "Easy.tla" ]; Do "echo nothing > .tlacache/Easy.tlaps/fingerprints; rm -rf .tlacache/Easy.tlaps/fingerprints.history/*"; T [ "Easy.tla" ]; Do "echo nothing > .tlacache/Easy.tlaps/fingerprints; rm -rf .tlacache/Easy.tlaps/fingerprints.history"; T [ "Easy.tla" ] ];
    "damaged, versions without fingerprints", [ T [ "Easy.tla" ]; T [ "Easy.tla" ]; T [ "Easy.tla" ]; Do (sh "cd %s; for d in *; do rm -f \"$d/fingerprints\"; break; done; mkdir 'a b' '.hidden'; touch -d @1000000000 'a b'; echo x > .hidden/fingerprints; echo nothing > ../fingerprints" history); T [ "Easy.tla" ] ];
    "other things in the history", [ T [ "Easy.tla" ]; Do (sh "cd %s; for i in 1 2 3 4 5 6 7 8; do mkdir old$i; echo $i > old$i/x; touch -d @$((1000000000 + i)) old$i; done; echo file > a_file; touch -d @1 a_file; ln -s /nowhere link; mkdir .hidden; touch -h -d @2 link; mkdir -p old1/deep/er; echo x > old1/deep/er/.y; chmod 400 old1/deep/er/.y; touch \"it's\" 'x$HOME' '-rf' '`id`'; touch -d @5 -- \"it's\" 'x$HOME' '-rf' '`id`'" history) ] @ many 4 [ T [ "Easy.tla" ] ];
    "equally old", [ T [ "Easy.tla" ]; Do (sh "cd %s; for i in 2025-06-01 2025-05-01 2025-07-01 2024-01-01 a 10 9 z 2 1 2025-06-02; do mkdir $i; touch -d @1000000000 $i; done" history); T [ "Easy.tla" ]; T [ "Easy.tla" ] ];
    "modes", [ T [ "Easy.tla" ]; Do "chmod 640 .tlacache/Easy.tlaps/fingerprints; chmod 444 Easy.tla"; T [ "Easy.tla" ]; Do "chmod 4755 Easy.tla"; T [ "Easy.tla" ]; Do "chmod 0 .tlacache/Easy.tlaps/fingerprints"; T [ "Easy.tla" ]; Do "chmod 644 .tlacache/Easy.tlaps/fingerprints"; T [ "Easy.tla" ] ];
    "access lists", [ T [ "Easy.tla" ]; Do "setfacl -m u:0:rw,g::- Easy.tla .tlacache/Easy.tlaps/fingerprints"; T [ "Easy.tla" ]; Do "setfacl -d -m u:0:rwx .tlacache/Easy.tlaps/fingerprints.history"; T [ "Easy.tla" ] ];
    "umask", [ Env ("umask 077;", [ "Easy.tla" ]); Env ("umask 022;", [ "Easy.tla" ]); Env ("umask 0;", [ "Easy.tla" ]) ];
    "links", [ T [ "Easy.tla" ]; Do "mv Easy.tla real; ln -s real Easy.tla"; T [ "Easy.tla" ]; Do "cd .tlacache/Easy.tlaps; mv fingerprints.history elsewhere; ln -s elsewhere fingerprints.history"; T [ "Easy.tla" ]; Do "cd .tlacache; mv Easy.tlaps there; ln -s there Easy.tlaps"; T [ "Easy.tla" ] ];
    "read only", [ T [ "Easy.tla" ]; Do (sh "chmod 555 %s" history); T [ "Easy.tla" ]; Do (sh "chmod 755 %s; chmod 555 .tlacache/Easy.tlaps" history); T [ "Easy.tla" ]; Do (sh "chmod 755 .tlacache/Easy.tlaps; chmod 0 %s" history); T [ "Easy.tla" ]; Do (sh "chmod 755 %s; chmod 555 .tlacache" history); T [ "Easy.tla" ]; T [ "Two.tla" ]; Do "chmod 755 .tlacache" ];
    "nothing can be written", [ Do "chmod 555 ."; T [ "Easy.tla" ]; Do "chmod 755 ."; T [ "Easy.tla" ]; Do "chmod 555 ."; T [ "Easy.tla" ]; T [ "--cleanfp"; "Easy.tla" ]; Do "chmod 755 ." ];
    "the history is a file", [ T [ "Easy.tla" ]; Do (sh "rm -r %s; echo x > %s" history history); T [ "Easy.tla" ]; Do (sh "rm %s; ln -s nowhere %s" history history); T [ "Easy.tla" ] ];
    "old versions that can't be removed", [ T [ "Easy.tla" ]; Do (sh "cd %s; for i in 1 2 3 4 5 6 7 8 9; do mkdir v$i; echo $i > v$i/x; chmod 555 v$i; done; touch -d @1000000000 v*" history) ] @ many 3 [ T [ "Easy.tla" ] ] @ [ Do (sh "chmod 755 %s/v*" history); T [ "Easy.tla" ] ];
    "cache elsewhere", many 3 [ T [ "--cache-dir"; "other"; "Easy.tla" ] ] @ [ T [ "--cache-dir"; "no/such/place"; "Easy.tla" ]; Env ("TLAPM_CACHE_DIR=third", [ "Easy.tla" ]); T [ "--cache-dir"; "a$HOME`id`"; "Easy.tla" ]; T [ "--cache-dir"; "./other/"; "Easy.tla" ] ];
    "saved modules", [ Env ("TLAPM_CACHE=gen", [ "Two.tla" ]); Env ("TLAPM_CACHE=use", [ "Two.tla" ]); Do "echo '\\* more' >> Two.tla"; Env ("TLAPM_CACHE=use", [ "Two.tla" ]); Do "printf 'garbage' | dd of=Easy.xtla bs=1 seek=40 conv=notrunc status=none"; Env ("TLAPM_CACHE=use", [ "Two.tla" ]); Do "rm Easy.tla"; Env ("TLAPM_CACHE=use", [ "Two.tla" ]) ];
    "nobody at home", [ Env ("env -u HOME -u LANG -u LC_ALL -u LC_CTYPE", [ "Easy.tla" ]); Do "chmod 555 .tlacache/Easy.tlaps/fingerprints.history"; Env ("env -u LANG -u LC_ALL -u LC_CTYPE", [ "Easy.tla" ]); Env ("env LC_ALL=C", [ "Easy.tla" ]); Env ("env LC_ALL=en_US.UTF-8", [ "Easy.tla" ]); Do "chmod 755 .tlacache/Easy.tlaps/fingerprints.history" ];
    "two at the same time", many 6 [ Both [ "Easy.tla" ] ];
    "a history with blanks, short", many 9 [ T [ "--cache-dir"; "with blanks"; "Easy.tla" ] ] ]

(** Everything that is there. What was made now has no time. *)
let state w =
  let l = run (sh "cd %s && find . -printf '%%P|%%y|%%m|%%U|%%G|%%l|%%T@|' \\( -type f -printf '%%s\\n' -o -printf '\\n' \\) | LC_ALL=C sort; getfacl -R -p . 2>/dev/null | grep -v '^$' | LC_ALL=C sort | uniq -c" (Filename.quote w)) in
  let now = Unix.gettimeofday () in
  let line s = match String.split_on_char '|' s with
    | [ n; k; m; u; g; l; t; z ] ->
        let t = if k = "d" || now -. float_of_string t < 3600. then "now" else t in
        (* A date in the fingerprints: a block of six numbers, a year of two bytes and five of one. *)
        let what = if k = "f" && not (Filename.check_suffix n ".xtla") && String.length m = 3 && m.[0] >= '4' then Digest.to_hex (Digest.string (read (Filename.concat w n) |> replace "\224\001\007.[@-\127][@-\127][@-\127][@-\127][@-\127]" "DATE" |> replace "tlapm_[0-9a-f]+" "tlapm_X")) else "" in
        let z = if k = "d" then "" else z in
        String.concat "|" [ n; k; m; u; g; l; t; z; what ]
    | _ -> s
  in
  String.concat "\n" (List.map line (String.split_on_char '\n' l)) |> replace "20[0-9][0-9]-[0-9][0-9]-[0-9][0-9]_[0-9][0-9]_[0-9][0-9]_[0-9][0-9]" "DATE" |> replace "tlapm_[0-9a-f]+" "tlapm_X"

let () =
  let rec options = function "-w" :: d :: l -> dir := d; options l | "-k" :: l -> keep := true; options l | "-v" :: l -> verbose := true; options l | l -> l in
  match options (List.tl (Array.to_list Sys.argv)) with
  | a :: b :: only ->
      (* Each run is in another directory. *)
      let full p = if Filename.is_relative p then Filename.concat (Sys.getcwd ()) p else p in let a = full a and b = full b in
      List.iter (fun p -> if Sys.command (Filename.quote p ^ " --version >/dev/null 2>&1") <> 0 then (prerr_endline (p ^ " does not run"); exit 2)) [ a; b ];
      if Filename.is_relative !dir then dir := Filename.concat (Sys.getcwd ()) !dir;
      ignore (Sys.command (sh "chmod -R u+rwx %s 2>/dev/null; rm -rf %s" !dir !dir)); Unix.mkdir !dir 0o755;
      let programs = [ "ref", a; "prt", b ] and bad = ref 0 and runs = ref 0 and files = ref 0 in
      let plain p s = s |> Str.global_replace (Str.regexp_string (Filename.dirname (Filename.dirname p))) "HOME" |> replace "/[^ ]*/\\(ref\\|prt\\)[0-9]*/" "WORK/" |> replace "20[0-9][0-9]-[0-9][0-9]-[0-9][0-9]_[0-9][0-9]_[0-9][0-9]_[0-9][0-9]" "DATE" |> replace "tlapm_[0-9a-f]+" "tlapm_X" |> replace "fpfile.ml\", line [0-9]+" "fpfile.ml\", line N" |> replace "^ *\\(Raised at\\|Re-raised at\\|Called from\\|Raised by primitive operation at\\) .*\n" "" in
      List.iteri (fun i (name, steps) -> if only = [] || List.mem name only then begin
        let base p = Filename.concat !dir (sh "%s%d" p i) in
        List.iter (fun (p, _) -> Unix.mkdir (base p) 0o755; write (Filename.concat (base p) "Easy.tla") easy; write (Filename.concat (base p) "Two.tla") two; ignore (Sys.command (sh "cd %s; touch -d '2020-10-11 12:13:14.151617181' *.tla" (base p)))) programs;
        List.iteri (fun k step ->
          let one (p, x) =
            let tlapm pre l = sh "%s %s --threads 1 %s </dev/null >%s 2>&1; echo \"exit $?\" >>%s" pre (Filename.quote x) (String.concat " " (List.map Filename.quote l)) (Filename.quote (base p ^ ".out")) (Filename.quote (base p ^ ".out")) in
            let line = match step with
              | Do s -> "{ " ^ s ^ "; } >" ^ Filename.quote (base p ^ ".out") ^ " 2>&1"
              | T l -> tlapm "" l | Env (v, l) -> tlapm v l
              | Both l -> let o = String.concat " " (List.map Filename.quote l) in sh "%s --threads 1 %s </dev/null >/dev/null 2>&1 & %s --threads 1 %s </dev/null >/dev/null 2>&1; echo $? >%s; wait" (Filename.quote x) o (Filename.quote x) o (Filename.quote (base p ^ ".out")) in
            ignore (Sys.command (sh "cd %s; %s" (Filename.quote (base p)) line));
            let s = state (base p) in files := max !files (List.length (String.split_on_char '\n' s)); plain x (read (base p ^ ".out")), s
          in
          (match step with Do _ -> () | _ -> incr runs; Unix.sleepf (let t = Unix.gettimeofday () in 1.01 -. (t -. floor t)));
          let l = List.map one programs in
          (match step, l with (T _ | Env _), (o, _) :: _ when find_text "exit 127" o || find_text "exit 126" o -> prerr_endline ("the reference was not started:\n" ^ o); exit 2 | _ -> ());
          (match l with
           | [ (o1, s1); (o2, s2) ] ->
               if !verbose then Printf.printf "%s, step %d:\n%s%s\n" name (k + 1) o1 s1;
               let sane s = let l = String.split_on_char '\n' s in let n p = List.length (List.filter (fun x -> Str.string_match (Str.regexp p) x 0) l) in sh "cache as it should be: %b" (n ".*history/DATE|d" > 0 && n ".*history/DATE|d" <= 10 && n ".*tlaps/fingerprints|f" = 1 && n ".*[.]tmp" = 0) in
               let o1, o2, s1, s2 = match step with Both _ -> "", "", sane s1, sane s2 | _ -> o1, o2, s1, s2 in
               if o1 <> o2 || s1 <> s2 then begin
                 incr bad; write (Filename.concat !dir "1") (o1 ^ "\n" ^ s1 ^ "\n"); write (Filename.concat !dir "2") (o2 ^ "\n" ^ s2 ^ "\n");
                 Printf.printf "DIFFERS %s, step %d\n%s%!" name (k + 1) (run (sh "diff %s/1 %s/2 | head -12" !dir !dir))
               end
           | _ -> ())) steps end) cases;
      Printf.printf "%d runs of each program, up to %d files and access lists, %d differ\n" !runs !files !bad; if not !keep then ignore (Sys.command (sh "chmod -R u+rwx %s; rm -rf %s" !dir !dir)); exit (if !bad = 0 then 0 else 1)
  | _ -> prerr_endline "history [-w DIR] [-k] [-v] REFERENCE PORT [NAME...]"; exit 2
