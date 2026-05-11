package com.example.reboost;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.engine.DiskCacheStrategy;
import com.bumptech.glide.request.RequestOptions;
import com.example.reboost.OnboardingItem;
import com.example.reboost.R;

import java.util.List;

public class OnboardingAdapter extends RecyclerView.Adapter<OnboardingAdapter.ViewHolder> {

    private List<OnboardingItem> list;

    public OnboardingAdapter(List<OnboardingItem> list) {
        this.list = list;
    }

    class ViewHolder extends RecyclerView.ViewHolder {
        ImageView image;
        TextView title, desc;

        ViewHolder(View view) {
            super(view);
            image = view.findViewById(R.id.img);
            title = view.findViewById(R.id.title);
            desc = view.findViewById(R.id.desc);
        }
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_onboarding, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        OnboardingItem item = list.get(position);
        
        // 🚀 Aggressive Downsampling to prevent "too large bitmap" crash
        // We limit to 720px width and use a hardware-efficient format
        Glide.with(holder.itemView.getContext())
                .load(item.image)
                .apply(new RequestOptions()
                        .override(720, 720) 
                        .centerInside()
                        .diskCacheStrategy(DiskCacheStrategy.ALL))
                .into(holder.image);
                
        holder.title.setText(item.title);
        holder.desc.setText(item.description);
    }

    @Override
    public int getItemCount() {
        return list.size();
    }
}
