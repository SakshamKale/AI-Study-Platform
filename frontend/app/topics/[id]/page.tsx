import { TopicDetailClient } from "@/components/TopicDetailClient";

export const instant = false;

export default async function TopicDetailPage(props: PageProps<"/topics/[id]">) {
  const { id } = await props.params;
  return <TopicDetailClient id={id} />;
}
