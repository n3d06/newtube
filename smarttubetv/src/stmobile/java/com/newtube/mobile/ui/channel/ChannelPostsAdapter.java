package com.newtube.mobile.ui.channel;

import android.content.Context;
import android.content.res.ColorStateList;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.core.widget.TextViewCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.liskovsoft.smartyoutubetv2.tv.R;
import com.newtube.mobile.ui.browse.VideoCardAdapter;
import com.newtube.mobile.ui.common.ChannelAvatars;
import com.newtube.mobile.ui.common.Links;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** NEWTUBE(channel-tabs): the Posts tab's rows; none while another tab shows. */
final class ChannelPostsAdapter extends RecyclerView.Adapter<ChannelPostsAdapter.Holder> {
    private static final int FOLDED_LINES = 5;

    interface Listener {
        void onLikeClicked(ChannelPost post);
        void onCommentsClicked(ChannelPost post);
    }

    private static final Object PAYLOAD_LIKE = new Object();

    private final Listener mListener;
    private final VideoCardAdapter.OnVideoClickListener mOnVideo;
    private final List<ChannelPost> mPosts = new ArrayList<>();
    private final Set<ChannelPost> mUnfolded = new HashSet<>();
    private boolean mShown;

    ChannelPostsAdapter(VideoCardAdapter.OnVideoClickListener onVideo, Listener listener) {
        mOnVideo = onVideo;
        mListener = listener;
    }

    boolean hasPosts() {
        return !mPosts.isEmpty();
    }

    void setShown(boolean shown) {
        if (mShown != shown) {
            mShown = shown;
            if (shown) {
                notifyItemRangeInserted(0, mPosts.size());
            } else {
                notifyItemRangeRemoved(0, mPosts.size());
            }
        }
    }

    void replace(List<ChannelPost> posts) {
        int old = getItemCount();
        mPosts.clear();
        mUnfolded.clear();
        notifyItemRangeRemoved(0, old);
        add(posts);
    }

    void add(List<ChannelPost> posts) {
        int start = mPosts.size();
        mPosts.addAll(posts);
        if (mShown) {
            notifyItemRangeInserted(start, posts.size());
        }
    }

    /** The like of one post changed. */
    void refreshLike(ChannelPost post) {
        int position = mPosts.indexOf(post);
        if (mShown && position >= 0) {
            notifyItemChanged(position, PAYLOAD_LIKE);
        }
    }

    /** The posts the account likes, by their ids. */
    void setLiked(Set<String> liked) {
        for (ChannelPost post : mPosts) {
            if (!post.liked && liked.contains(post.id)) {
                post.liked = true; // YouTube's count has it already
                refreshLike(post);
            }
        }
    }

    @Override
    public int getItemCount() {
        return mShown ? mPosts.size() : 0;
    }

    @NonNull
    @Override
    public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_channel_post, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position) {
        holder.bind(mPosts.get(position));
    }

    @Override
    public void onBindViewHolder(@NonNull Holder holder, int position, @NonNull List<Object> payloads) {
        if (payloads.contains(PAYLOAD_LIKE)) {
            holder.bindLike();
        } else {
            super.onBindViewHolder(holder, position, payloads);
        }
    }

    final class Holder extends RecyclerView.ViewHolder {
        private final ImageView mAvatar = itemView.findViewById(R.id.channel_post_avatar);
        private final TextView mAuthor = itemView.findViewById(R.id.channel_post_author);
        private final TextView mTime = itemView.findViewById(R.id.channel_post_time);
        private final TextView mText = itemView.findViewById(R.id.channel_post_text);
        private final View mMore = itemView.findViewById(R.id.channel_post_more);
        private final View mImagesScroll = itemView.findViewById(R.id.channel_post_images_scroll);
        private final LinearLayout mImages = itemView.findViewById(R.id.channel_post_images);
        private final LinearLayout mChoices = itemView.findViewById(R.id.channel_post_choices);
        private final TextView mVotes = itemView.findViewById(R.id.channel_post_votes);
        private final View mVideoRow = itemView.findViewById(R.id.video_card_root);
        private final VideoCardAdapter.VideoViewHolder mVideo;
        private final View mCounts = itemView.findViewById(R.id.channel_post_counts);
        private final TextView mLikes = itemView.findViewById(R.id.channel_post_likes);
        private final TextView mComments = itemView.findViewById(R.id.channel_post_comments);
        private ChannelPost mPost;

        Holder(View view) {
            super(view);
            mVideo = new VideoCardAdapter.VideoViewHolder(mVideoRow, mOnVideo);
            View.OnClickListener unfold = v -> {
                mUnfolded.add(mPost);
                bindText();
            };
            mMore.setOnClickListener(unfold);
            mLikes.setOnClickListener(v -> mListener.onLikeClicked(mPost));
            mComments.setOnClickListener(v -> mListener.onCommentsClicked(mPost));
            itemView.findViewById(R.id.channel_post_share).setOnClickListener(v ->
                    Links.share(v.getContext(), "https://www.youtube.com/post/" + mPost.id));
        }

        void bind(ChannelPost post) {
            mPost = post;
            mAuthor.setText(post.author);
            mTime.setText(post.time);
            ChannelAvatars.show(mAvatar, post.avatarUrl);
            mText.setVisibility(post.text.length() > 0 ? View.VISIBLE : View.GONE);
            mText.setText(post.text);
            bindText();
            bindImages();

            mChoices.removeAllViews();
            for (String choice : post.choices) {
                TextView row = (TextView) LayoutInflater.from(itemView.getContext())
                        .inflate(R.layout.item_channel_post_choice, mChoices, false);
                row.setText(choice);
                mChoices.addView(row);
            }
            mVotes.setText(post.votes);
            mVotes.setVisibility(post.votes.isEmpty() ? View.GONE : View.VISIBLE);

            mVideoRow.setVisibility(post.video != null ? View.VISIBLE : View.GONE);
            if (post.video != null) {
                mVideo.bind(post.video, null);
            }

            mCounts.setVisibility(post.id.isEmpty() ? View.GONE : View.VISIBLE);
            bindLike();
            mComments.setText(post.comments);
            mComments.setContentDescription(itemView.getContext().getString(R.string.mobile_comments_title)
                    + " " + post.comments);
        }

        void bindLike() {
            Context context = itemView.getContext();
            int color = ContextCompat.getColor(context, mPost.liked
                    ? R.color.mobile_color_on_surface : R.color.mobile_color_on_surface_secondary);
            mLikes.setCompoundDrawablesRelativeWithIntrinsicBounds(mPost.liked
                    ? R.drawable.ic_watch_thumb_up : R.drawable.ic_watch_thumb_up_outline, 0, 0, 0);
            TextViewCompat.setCompoundDrawableTintList(mLikes, ColorStateList.valueOf(color));
            mLikes.setTextColor(color);
            mLikes.setText(mPost.likes);
            mLikes.setSelected(mPost.liked);
            mLikes.setContentDescription(context.getString(R.string.mobile_channel_post_like) + " " + mPost.likes);
        }

        /** Links work once the whole text shows: a movement method would undo the cut. */
        private void bindText() {
            ChannelPost post = mPost;
            boolean unfolded = mUnfolded.contains(post);
            mMore.setVisibility(View.GONE);
            mText.setMovementMethod(null);
            mText.setMaxLines(unfolded ? Integer.MAX_VALUE : FOLDED_LINES);
            mText.setEllipsize(unfolded ? null : TextUtils.TruncateAt.END);
            if (unfolded) {
                mText.setMovementMethod(LinkMovementMethod.getInstance());
                return;
            }
            mText.post(() -> {
                if (mPost != post || mUnfolded.contains(post) || mText.getLayout() == null) {
                    return;
                }
                int lines = mText.getLayout().getLineCount();
                if (lines > FOLDED_LINES || lines > 0 && mText.getLayout().getEllipsisCount(lines - 1) > 0) {
                    mMore.setVisibility(View.VISIBLE);
                } else {
                    mText.setMovementMethod(LinkMovementMethod.getInstance());
                }
            });
        }

        /** One picture fills the row; several stand side by side and scroll. */
        private void bindImages() {
            for (int i = 0; i < mImages.getChildCount(); i++) {
                Glide.with(itemView.getContext()).clear(mImages.getChildAt(i));
            }
            mImages.removeAllViews();
            int count = mPost.images.size();
            mImagesScroll.setVisibility(count > 0 ? View.VISIBLE : View.GONE);
            mImagesScroll.scrollTo(0, 0);
            android.util.DisplayMetrics metrics = itemView.getResources().getDisplayMetrics();
            int gap = Math.round(8 * metrics.density);
            int full = Math.min(metrics.widthPixels, Math.round(480 * metrics.density));
            int side = count > 1 ? 2 * gap : 0; // one picture goes edge to edge
            mImagesScroll.setPadding(side, 0, side, 0);
            for (int i = 0; i < count; i++) {
                ChannelPost.Image image = mPost.images.get(i);
                int width = count > 1 ? full * 4 / 5 : full;
                float ratio = image.ratio > 0 ? Math.max(0.8f, image.ratio) : 1f;
                int height = count > 1 ? width : Math.round(width / ratio);
                ImageView view = new ImageView(itemView.getContext());
                view.setScaleType(ImageView.ScaleType.CENTER_CROP);
                if (count > 1) {
                    view.setBackgroundResource(R.drawable.bg_channel_post_image);
                    view.setClipToOutline(true);
                }
                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(width, height);
                params.setMarginEnd(i < count - 1 ? gap : 0);
                mImages.addView(view, params);
                Glide.with(itemView.getContext()).load(image.url).override(width, height).centerCrop().into(view);
            }
        }
    }
}
