drop extension if exists "pg_net";

drop policy "Allow public read access on questions" on "public"."questions";


  create policy "Allow public read access on questions"
  on "public"."questions"
  as permissive
  for select
  to anon, authenticated
using (true);



  create policy "Main Insert Policy"
  on "storage"."objects"
  as permissive
  for insert
  to public
with check ((bucket_id = ANY (ARRAY['fraud-images'::text, 'fraud-audios'::text])));



  create policy "Main Select Policy"
  on "storage"."objects"
  as permissive
  for select
  to public
using ((bucket_id = ANY (ARRAY['fraud-images'::text, 'fraud-audios'::text])));



  create policy "Main Update Policy"
  on "storage"."objects"
  as permissive
  for update
  to public
using ((bucket_id = ANY (ARRAY['fraud-images'::text, 'fraud-audios'::text])));



