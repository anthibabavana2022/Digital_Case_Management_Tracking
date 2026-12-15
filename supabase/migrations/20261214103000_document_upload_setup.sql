
-- 1. Create private storage bucket
INSERT INTO storage.buckets (
    id,
    name,
    public,
    file_size_limit,
    allowed_mime_types
)
VALUES (
    'documents',
    'documents',
    false,
    10485760,
    ARRAY[
        'application/pdf',
        'image/jpeg',
        'image/png'
    ]
)
ON CONFLICT (id) DO UPDATE
SET
    public = false,
    file_size_limit = 10485760,
    allowed_mime_types = ARRAY[
        'application/pdf',
        'image/jpeg',
        'image/png'
    ];

-- 2. Create documents table if it does not exist
CREATE TABLE IF NOT EXISTS public.documents (
    id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
    file_name text NOT NULL,
    file_path text NOT NULL,
    case_id text NOT NULL,
    uploaded_by uuid NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    upload_date timestamptz NOT NULL DEFAULT now(),
    mime_type text,
    file_size bigint
);

-- 3. Add missing columns safely
ALTER TABLE public.documents
    ADD COLUMN IF NOT EXISTS file_name text,
    ADD COLUMN IF NOT EXISTS file_path text,
    ADD COLUMN IF NOT EXISTS case_id text,
    ADD COLUMN IF NOT EXISTS uploaded_by uuid,
    ADD COLUMN IF NOT EXISTS upload_date timestamptz DEFAULT now(),
    ADD COLUMN IF NOT EXISTS mime_type text,
    ADD COLUMN IF NOT EXISTS file_size bigint;

-- 4. Enable Row Level Security
ALTER TABLE public.documents ENABLE ROW LEVEL SECURITY;

-- 5. Give authenticated users required permissions
GRANT USAGE ON SCHEMA public TO authenticated;
GRANT SELECT, INSERT ON TABLE public.documents TO authenticated;

-- 6. Remove public access
REVOKE ALL ON TABLE public.documents FROM anon;

-- 7. Remove old policies before creating new ones
DROP POLICY IF EXISTS "Users can upload their own documents"
ON public.documents;

DROP POLICY IF EXISTS "Users can view their own documents"
ON public.documents;

-- 8. Allow users to insert their own documents
CREATE POLICY "Users can upload their own documents"
ON public.documents
FOR INSERT
TO authenticated
WITH CHECK (
    uploaded_by = auth.uid()
);

-- 9. Allow users to view their own documents
CREATE POLICY "Users can view their own documents"
ON public.documents
FOR SELECT
TO authenticated
USING (
    uploaded_by = auth.uid()
);

-- 10. Storage permissions
DROP POLICY IF EXISTS "Users can upload their own files"
ON storage.objects;

DROP POLICY IF EXISTS "Users can view their own files"
ON storage.objects;

DROP POLICY IF EXISTS "Users can update their own files"
ON storage.objects;

DROP POLICY IF EXISTS "Users can delete their own files"
ON storage.objects;

CREATE POLICY "Users can upload their own files"
ON storage.objects
FOR INSERT
TO authenticated
WITH CHECK (
    bucket_id = 'documents'
    AND (storage.foldername(name))[1] = auth.uid()::text
);

CREATE POLICY "Users can view their own files"
ON storage.objects
FOR SELECT
TO authenticated
USING (
    bucket_id = 'documents'
    AND (storage.foldername(name))[1] = auth.uid()::text
);

CREATE POLICY "Users can update their own files"
ON storage.objects
FOR UPDATE
TO authenticated
USING (
    bucket_id = 'documents'
    AND (storage.foldername(name))[1] = auth.uid()::text
)
WITH CHECK (
    bucket_id = 'documents'
    AND (storage.foldername(name))[1] = auth.uid()::text
);

CREATE POLICY "Users can delete their own files"
ON storage.objects
FOR DELETE
TO authenticated
USING (
    bucket_id = 'documents'
    AND (storage.foldername(name))[1] = auth.uid()::text
);
